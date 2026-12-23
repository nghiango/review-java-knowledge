# Spring Security Architecture & Concepts

## 1. Authentication vs Authorization

Security in Spring is architected around two decoupled concerns:

```mermaid
flowchart TD
    Req[Incoming HTTP Request] --> AuthN[Authentication: WHO are you?]
    AuthN -->|Success: Principal Established| AuthZ[Authorization: WHAT can you do?]
    AuthN -->|"Failure: REST commonly 401; browser login may redirect"| EntryPoint["Authentication failure handler / entry point"]

    AuthZ -->|Allowed: Role / Scope / Ownership Match| Target[Resource Controller / Service]
    AuthZ -->|"Denied: authenticated user commonly gets 403"| DeniedHandler[AccessDeniedHandler]
```

- **Authentication (AuthN)**: Validates identity using credentials (passwords, JWT bearer tokens, client certificates, API keys) and constructs an `Authentication` object inside `SecurityContextHolder`.
- **Authorization (AuthZ)**: Evaluates whether the authenticated principal possesses the required roles (`hasRole('ADMIN')`), scopes (`hasAuthority('SCOPE_read')`), or resource ownership attributes.

### Example — Authenticate the caller and authorize the route

The lab's HTTP Basic configuration authenticates credentials. After authentication, the route
rules decide what the principal can access.

```java
--8<-- "modules/11-spring-security/src/main/java/lab/springsecurity/filterchain/SafeSecurityFilterChainConfig.java:17:29"
```

| Request | Expected result |
|---|---|
| No credentials on `/api/public/status` | The public rule allows access. |
| No credentials on `/api/admin/metrics` | HTTP Basic challenges the caller with 401. |
| Valid credentials with only `ROLE_USER` on `/api/admin/metrics` | The admin rule denies access with 403. |
| Valid credentials with `ROLE_ADMIN` on `/api/admin/metrics` | The request reaches the controller. |

For browser security controls, see the [session-backed chain](#6-csrf-cors-security-rules).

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
    FCP --> F1 --> F2 --> F3 --> F4 --> F5 --> F6 --> Rest["Remaining servlet filter chain"]
    Rest --> DS["DispatcherServlet"] --> Controller["Mapped controller"]
```

This is an **illustrative subset**, not a fixed universal filter list. Login, Basic, resource-server,
session, and other features contribute different filters. Authentication filters normally handle
their own authentication failures; `ExceptionTranslationFilter` translates downstream security
exceptions. An anonymous user denied access commonly triggers authentication through an entry point,
while an authenticated user with insufficient permission normally receives 403. MVC advice is not
an automatic error handler for failures originating in security filters.

### Defaults and deliberate configuration

With Spring Security on the classpath, Boot's default servlet web security requires authentication
and configures form login/HTTP Basic behavior. Content negotiation affects whether a client sees a
login redirect or an authentication challenge. Boot can supply an in-memory user and generated
password when no alternative authentication setup is configured — development convenience, not a
production identity strategy. Never publish that password in logs or diagnostics.

Declaring a `SecurityFilterChain` replaces the default **web security configuration**, not necessarily
the default user-details setup. Configure authentication and authorization deliberately and cover
all application paths. `permitAll()` allows a request through authorization while keeping the security
filters; ignoring a path bypasses the chain and its protections.

### Multiple chains: choose a chain, then choose a rule

| Mechanism | Question | Example |
|---|---|---|
| `@Order` on chain beans | Which matching chain is considered first? | API chain before browser fallback |
| `http.securityMatcher(...)` | Does this whole chain apply to the request? | API chain matches `/api/**` |
| `authorizeHttpRequests().requestMatchers(...)` | What permission applies within that selected chain? | `/api/admin/**` requires `ADMIN` |
| `anyRequest()` inside a chain | What about the rest of this chain's matched requests? | Authenticate or deny explicitly |

**First matching chain wins; chains are not merged.** Put a fallback chain last with no restrictive
chain matcher. Otherwise a request matching no chain is not protected by Spring Security.
Within authorization rules, place specific paths before broad ones and define a deliberate fallback.

Example: `/api/admin/report` selects the API chain and its admin rule. `/account` selects the browser
fallback and can use session/form login. A broad first chain matching everything would shadow the
API chain; a lone API-only chain would leave `/account` outside security.

See the [OAuth 2.0 example with two chains](#oauth-20-and-oidc-in-spring-boot) for the Java configuration.

Custom filters need an intentional position (`addFilterBefore`/`addFilterAfter`) relative to the
identity and authorization they require. Avoid accidental duplicate servlet and security-chain
registration of the same filter.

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
| **BCrypt** | Built-in 128-bit salt | Configurable logarithmic cost; benchmark on deployment hardware | Adaptive cost, but not memory-hard | `{bcrypt}` (factory encoding default) |
| **Argon2id** | Cryptographic salt | Tune memory, iterations, and parallelism | Memory-hard; protection depends on parameters | `{argon2}` (versioned IDs also exist) |
| **PBKDF2** | Configurable salt | Tune iterations and PRF to current guidance | CPU-cost-based, not memory-hard | `{pbkdf2}` (versioned IDs also exist) |
| **Raw MD5 / SHA-1** | No safe password-storage scheme by themselves | Too fast for password storage | Unsuitable even with an added salt | Do not use for new password storage |

### Encoding, verification, and migration

`DelegatingPasswordEncoder` stores an `{id}` prefix so verification can select the original encoder.
For `{bcrypt}...`, `matches(raw, encoded)` extracts the stored BCrypt parameters and salt — do not
hash again with a new random salt and compare strings. Encoding the same password twice should
normally produce different stored hashes.

On successful login, `upgradeEncoding` can indicate that a hash needs upgrading; supported
provider/user-details-password-service integration can persist the replacement. Do not switch the
encoding algorithm and silently invalidate all existing hashes. Treat legacy encoders as a controlled
migration path, never a reason to allow plaintext or `{noop}` passwords in production.

Benchmark a suitable verification cost under realistic login concurrency. Excessively expensive
hashing without throttling can exhaust authentication capacity. Password hashes are still sensitive:
restrict access, never log raw passwords, and do not expose hashes in API responses.

### Example — Store a hash and verify a login

The registration service calls `encode` before storing the account. Its login check passes the
submitted password and the existing hash to `matches`, which can use the salt and work factor
recorded in that hash.

```java
--8<-- "modules/11-spring-security/src/main/java/lab/springsecurity/passwords/UserRegistrationService.java:31:46"
```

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

### Example — Authorize using the stored invoice owner

The controller supplies the authenticated principal's name and admin authority to the service.
The service looks up the requested invoice and checks its stored owner before returning it.

```java
--8<-- "modules/11-spring-security/src/main/java/lab/springsecurity/idor/InvoiceService.java:25:38"
```

For a production database, use a stable identity or tenant ID in an owner-scoped query.
This lab uses usernames and an in-memory store.

---

## 5. JWT Authentication & Cryptographic Verification

### JWT, access token, refresh token, and ID token

| Term | Definition | When and why |
|---|---|---|
| **JWT** | JSON Web Token, a format for carrying claims between parties. It can be signed or encrypted. | Use signed JWT access tokens when resource servers need local validation and can tolerate revocation taking effect at expiry or through an additional check. |
| **Access token** | A credential issued by an authorization server for calling a protected API with limited permissions. It can be a JWT or an opaque value. | Send a bearer access token to the intended resource server in `Authorization: Bearer …`. Keep its lifetime short. An opaque token can be validated through introspection when the API needs a central active-token decision. |
| **Refresh token** | An optional credential the client exchanges at the authorization server's token endpoint for a new access token. Its format is the issuer's choice. | Use it when a client needs access beyond the access token's lifetime without another interactive sign-in. Store it securely, keep it out of resource API calls, and follow the issuer's rotation and revocation policy. |
| **ID token** | An OpenID Connect JWT that conveys the authentication result to the client that initiated login. | Use it to establish the user's identity at the relying party. Send the API an access token whose audience names that API. |

For example, an invoice app receives an access token valid for five minutes. It sends that token
to the invoice API. When the token expires, the app can use its refresh token at the issuer's
token endpoint, if the issuer granted one. If rotation returns a replacement refresh token, the
client retains the replacement and discards the previous token. If renewal fails because the
grant expired or was revoked, the user signs in again.

[JWT specification](https://www.rfc-editor.org/rfc/rfc7519) ·
[OAuth 2.0 token model](https://www.rfc-editor.org/rfc/rfc6749) ·
[OAuth 2.0 security best practices](https://www.rfc-editor.org/rfc/rfc9700) ·
[OpenID Connect Core](https://openid.net/specs/openid-connect-core-1_0.html)

A **signed JWT using JWS compact serialization** commonly contains three Base64Url-encoded
segments separated by periods. JWTs may also be encrypted (JWE); encoding/signing alone does not
hide claims. Never treat readable token payloads as a place to store secrets:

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
4. **Issuer (`iss`) & Audience (`aud`)**: Trust the expected issuer and require the intended API audience; signature validity alone is insufficient.
5. **Not-before (`nbf`) and clock skew**: Reject not-yet-valid tokens when that claim is present; allow only deliberate bounded clock tolerance. Require appropriate expiry under the token contract.

### Example — Verify expiration with a negative test

The test creates an already expired lab token, then checks that validation rejects it before
the caller receives claims. A production resource server also needs the issuer and audience
checks described above.

```java
--8<-- "modules/11-spring-security/src/test/java/lab/springsecurity/jwt/JwtTokenValidatorTest.java:38:47"
```

### Token lifecycle and key rotation

Prefer Spring OAuth2 Resource Server with a configured `JwtDecoder` and validators over hand-written
token parsing. Verify the actual decoder configuration: do not assume issuer configuration alone
adds the audience requirement for your API. Bearer tokens must travel over TLS and must not be logged.

A trusted issuer's JWKS endpoint publishes verification keys. During rotation, publish the new key
before using it and retain old verification keys for the accepted token lifetime/skew as appropriate.
A `kid` selects among trusted keys; it is not permission to fetch an arbitrary URL from an untrusted
header. Account for key-cache refresh, issuer availability, and outbound request timeouts.

| Choice | Benefit | Trade-off |
|---|---|---|
| Locally validated JWT | API can validate without per-request introspection | Revocation/role changes may not take effect until expiry unless additional checks exist |
| Opaque token + introspection | Central active-token/claims decision | Network dependency; introspection caching delays changes |
| Short-lived access token + controlled refresh | Limits exposure window | Refresh tokens need secure storage, rotation/reuse policy, and revocation support at the authorization server |

Logging out of an application session does not automatically revoke a stolen JWT. Define expiry,
revocation, and key-compromise procedures explicitly. ID tokens identify a login to their client;
they are not substitutes for API access tokens.

### Roles, authorities, and claims are not interchangeable

| Check / input | Default interpretation | Example outcome |
|---|---|---|
| `hasRole("ADMIN")` | Checks authority `ROLE_ADMIN` | Authority `ADMIN` alone does not satisfy it |
| `hasAuthority("SCOPE_read")` | Exact authority match | Useful for OAuth2 scope-based access |
| JWT `scope` / `scp` | Default resource-server conversion maps scopes with `SCOPE_` prefix | `read` becomes `SCOPE_read` |
| Custom JWT `roles` claim | Not automatically mapped by the default scope converter | Configure an explicit converter if this is your issuer's contract |

Authorities must come from validated identity/claims and deliberate mapping, not a user-supplied
request header or payload. A token containing `ROLE_ADMIN` as text is not enough unless validation
and conversion have established that authority.

---

## 6. CSRF & CORS Security Rules

- **CSRF (Cross-Site Request Forgery):** abuses credentials automatically attached by browsers,
  including session cookies, cookie-carried tokens, and potentially HTTP Basic authentication.
  A stateless server can still be vulnerable. Protect state-changing browser requests with the
  configured CSRF token mechanism; SameSite cookies are defense-in-depth, not a universal replacement.
  Default token/header conventions depend on the repository (`X-CSRF-TOKEN` vs `X-XSRF-TOKEN`).
  Consider disabling CSRF only for a deliberately scoped API whose authentication relies exclusively
  on bearer tokens explicitly attached in `Authorization`, with no ambient browser credentials.
- **CORS:** controls browser cross-origin access; it is not authentication, authorization, or a
  firewall against non-browser clients. Use explicit trusted origins, methods, and headers.
  Handle preflight before authentication rejects its credential-less `OPTIONS` request.
  Do not grant arbitrary origins credentialed access: `allowedOriginPatterns("*")` with
  `allowCredentials(true)` can effectively trust every requesting origin.

**Example:** session-authenticated browser POST without a valid CSRF token should fail even if its
session is authenticated. Adding a permissive CORS rule is not a fix for that rejection. Conversely,
a valid preflight does not authorize the subsequent operation.

### Example — Configure a browser security chain

The session example wires form login, a cookie-backed CSRF token repository, and a CORS source
into the same chain. The CORS source allows specific origins and permits the
`X-XSRF-TOKEN` header on API requests. Browser JavaScript needs access to the CSRF cookie
for this pattern, which explains the `withHttpOnlyFalse()` setting on that cookie. On each
unsafe request the SPA sends the cookie value as `X-XSRF-TOKEN`. The session cookie keeps
its own independent settings. This cookie-to-header flow assumes the SPA can read the
cookie on its own origin. A SPA on a different origin can obtain a token from a dedicated
endpoint exposed to its explicitly allowed origin.

```java
--8<-- "modules/11-spring-security/src/main/java/lab/springsecurity/csrf/SafeSessionSecurityConfig.java:25:54"
```

The handler reads the raw header value for SPA requests and keeps masked tokens for submitted
forms. It also materializes the deferred token so the browser can obtain a new cookie. After
successful login or logout, make a fresh GET before the next mutation. A SPA that renders a
public screen can use its public entry route for that GET.
[Spring Security 6.4 SPA CSRF configuration](https://docs.spring.io/spring-security/reference/6.4/servlet/exploits/csrf.html#csrf-integration-javascript-spa).

```java
--8<-- "modules/11-spring-security/src/main/java/lab/springsecurity/csrf/SafeSessionSecurityConfig.java:56:76"
```

## 7. Sessions, stateless APIs, and OAuth2/OIDC

### Where authentication survives between requests

| Model | Request flow | Trade-off / responsibility |
|---|---|---|
| Session-backed | Login → save context through a security-context repository → later cookie identifies the session | Session lifecycle, fixation protection, secure cookies, CSRF, and logout invalidation |
| Stateless bearer API | Each request carries an access token → validate → establish context for that request | Token expiry/revocation and downstream validation; no reliance on stored session authentication |

`SessionCreationPolicy.STATELESS` tells Spring Security not to create/use an HTTP session to obtain
the security context; other application code can still create sessions. It does not mean CSRF is
inapplicable or tokens are revocable. In Security 6, `SecurityContextHolderFilter` loads context but
does not automatically save arbitrary manual changes: use the configured authentication flow or
explicitly save through the appropriate `SecurityContextRepository` when persistence is intended.

For session applications, retain session-fixation defenses, use TLS and appropriate `Secure`,
`HttpOnly`, and SameSite cookie attributes. Logout invalidates server-side session state according
to configuration; it cannot undo data already disclosed or necessarily revoke external access tokens.

### Example — Set a stateless session policy

This excerpt isolates the session setting. A bearer API also needs an authentication mechanism,
such as `oauth2ResourceServer` with JWT validation.

```java
--8<-- "modules/11-spring-security/src/main/java/lab/springsecurity/csrf/SafeStatelessSecurityConfig.java:19:20"
```

### OAuth2 roles and OpenID Connect

| Role / feature | Responsibility | Spring use |
|---|---|---|
| Authorization server | Authenticates/consents as appropriate and issues tokens | External identity platform or separately configured authorization server |
| OAuth2 client | Obtains and uses access tokens for downstream APIs | `oauth2Client`; authorized-client support |
| Resource server | Validates access tokens and authorizes API operations | `oauth2ResourceServer` with JWT or opaque token support |
| OpenID Connect | Identity layer over OAuth2, including ID token and UserInfo semantics | `oauth2Login` for an OIDC provider using `openid` scope |

OAuth2 is delegated authorization; OIDC adds standardized identity/login. A Boot API validating
JWTs is not automatically an authorization server. A web application can be both an OIDC client
for login and a client of downstream APIs; those responsibilities are distinct from its API security.
For interactive clients, use supported authorization-code flows with appropriate PKCE/state/nonce
handling rather than inventing token exchanges. Store client secrets outside source control.

### OAuth 1.0a legacy integration

Use OAuth 1.0a when an existing provider requires it. The client obtains temporary credentials,
redirects the user for approval, then exchanges the temporary credentials and returned verifier
for token credentials. A maintained OAuth 1.0a client library should generate the signature for
each signed request. For HMAC-SHA1, the credentials' secrets form the signing key, and the
normalized request parameters, HTTP method, and base URI form the signature input. The wire
example uses placeholder signatures, tokens, and timestamps.

```http
--8<-- "modules/11-spring-security/src/examples/resources/oauth/oauth1-flow.http"
```

In Java, an OAuth 1.0a client such as ScribeJava exposes this sequence as
`getRequestToken` → `getAuthorizationUrl` → `getAccessToken` → `signRequest`.
Bind the temporary credentials to the initiating session and compare the callback's
`oauth_token` to the stored temporary token before exchanging it.
[ScribeJava OAuth 1.0a Java implementation example](https://github.com/scribejava/scribejava/blob/master/scribejava-apis/src/test/java/com/github/scribejava/apis/examples/TwitterExample.java) ·
[RFC 5849 worked signature example](https://www.rfc-editor.org/rfc/rfc5849#section-3.4.1.1).

### OAuth 2.0 and OIDC in Spring Boot

Use authorization code with PKCE for user-delegated access. Add the `openid` scope when the
browser app needs OIDC login. Use client credentials for a trusted service acting as itself
without a user. That service obtains its own access token and generally requests another with
its client credentials when the token expires.

This example combines an OIDC browser app with an invoice resource API. In a Spring Boot
servlet application with `spring-boot-starter-oauth2-client` and
`spring-boot-starter-oauth2-resource-server`, register the following chains and put the YAML
in the application's `application.yml`. The chains are an alternative configuration to the
lab's standalone security configurations.

```java
--8<-- "modules/11-spring-security/src/examples/java/lab/springsecurity/oauth/OAuth2SecurityChains.java"
```

```yaml
--8<-- "modules/11-spring-security/src/examples/resources/oauth/application.yml"
```

1. **Browser login.** Register `{baseUrl}/login/oauth2/code/employee-login` as the exact callback
   with your provider, substituting your application's origin for `{baseUrl}`. Start at
   `/oauth2/authorization/employee-login`. Spring redirects to the provider, exchanges the returned
   code server-side, validates the ID token, and establishes the browser session. The provider
   registration and client configuration must support PKCE when required.
2. **API call.** Send `GET /api/invoices/42` with a bearer access token from that issuer,
   audience `invoices-api`, and scope `invoices.read`. The API chain validates the JWT and
   checks for `SCOPE_invoices.read`. An invalid or absent bearer token gets 401. A valid
   token without the required scope gets 403. An allowed request still needs the endpoint's
   object-level authorization checks.
3. **Chain selection.** `/api/**` always selects the first chain. A browser session alone
   cannot authenticate those requests. Other routes go to the browser chain, which redirects
   an unauthenticated browser into the configured login flow.

[Spring Security OAuth 2.0 Login configuration](https://docs.spring.io/spring-security/reference/6.4/servlet/oauth2/login/core.html) ·
[Spring Security JWT resource server](https://docs.spring.io/spring-security/reference/6.4/servlet/oauth2/resource-server/jwt.html).

## 8. Method security and object-level authorization

```java
--8<-- "modules/11-spring-security/src/main/java/lab/springsecurity/methodsecurity/MethodSecurityConfig.java:6:8"
```

`@EnableMethodSecurity` enables pre/post annotations by default; `@Secured` and JSR-250
`@RolesAllowed` require `securedEnabled` and `jsr250Enabled`, respectively. Defining an HTTP
filter chain alone does not enable method security.

```java
--8<-- "modules/11-spring-security/src/main/java/lab/springsecurity/methodsecurity/DocumentService.java:40:43"
```

On a call through the managed proxy, `deleteDocument` requires `ROLE_ADMIN` before it removes data.
Plain construction and self-invocation bypass proxy advice. Treat `final`/`private` method restrictions
as proxy-design concerns; do not assume annotation presence proves enforcement.

| Annotation | Timing | Important limitation |
|---|---|---|
| `@PreAuthorize` | Before invocation | Expressions must use trusted identity and authoritative resource data |
| `@PostAuthorize` | After method returns | Can prevent returning data but cannot undo side effects already performed |
| `@PreFilter` / `@PostFilter` | Filter collection arguments/results | Not a replacement for efficient tenant/owner constraints in database queries |

**Ownership pitfall:** checking `#owner == authentication.name` is unsafe if `owner` comes directly
from the request and is not verified against the stored object's owner. An attacker can submit their
own name with someone else's object ID. Load/check authoritative ownership (or query by both ID and
trusted owner/tenant), then apply the mutation consistently. The existing `updateDocument` example
must not be treated as proof of safe ownership authorization merely because it has `@PreAuthorize`.

Use safe expression inputs, retained parameter-name metadata where needed, and small authorization
collaborators for complex rules. Test wrong-owner and cross-tenant access, not just wrong roles.

## 9. Production defenses and security verification

### Headers, input boundaries, and secret handling

- Spring Security supplies several default headers, including content-type sniffing and frame
  protections; HSTS is normally written on secure requests. Verify deployed responses and trusted
  proxy/TLS handling rather than assuming a header appears on every connection.
- CSP is application-specific and is not supplied as a universal safe policy. Choose sources for
  actual scripts/styles and consider report-only rollout; do not casually allow unsafe inline scripts.
- Validate length, format, ranges, and payload size, but do not confuse validation with authorization.
  Bind dedicated request DTOs; do not let clients assign roles, ownership, or privileged entity fields.
  Use parameterized SQL and context-appropriate output encoding — validation alone does not prevent
  injection or XSS.
- Keep passwords, tokens, signing keys, and client secrets out of repositories, URLs, traces, and
  exception messages. Use managed secret storage/mounts, restricted access, audited rotation, and
  credential redaction. Never log the `Authorization` header or entire authentication object.

### Example — Reject credentials from audit output

This branch of the lab's redaction helper replaces the entire Basic credentials value with a
fixed marker. Basic credentials are encoded and can be decoded, so the marker is safe to log.

```java
--8<-- "modules/11-spring-security/src/main/java/lab/springsecurity/sanitization/SecurityAuditFilter.java:45:48"
```

### Rate limiting and brute-force resistance

Apply bounded login attempts using signals such as account and trusted client/network identity.
Use a shared enforcement mechanism across replicas when a per-instance limit would be bypassed.
Return appropriate throttling responses (commonly 429) and generic authentication errors that avoid
account enumeration. Hard account lockouts can let attackers deny service to legitimate users;
balance progressive delays, MFA, recovery, and alerting. Rate limits do not replace authorization.
Do not trust arbitrary forwarded headers as the client address without trusted-proxy configuration.

### Risk → control → negative test

This is an OWASP-oriented mapping, not a complete compliance checklist:

| Risk | Control | Verify |
|---|---|---|
| Broken access control / IDOR | Deny-by-default rules plus owner/tenant checks | Alice cannot read or mutate Bob's resource |
| Authentication/cryptographic failures | Adaptive password hashing; validated expiring tokens | Wrong password, expired token, wrong issuer/audience/algorithm all fail |
| Injection / mass assignment | Parameterized queries and narrow DTOs | Special input cannot change query structure or grant roles |
| Security misconfiguration | Explicit chain coverage, protected diagnostics, controlled CORS | Unmatched/new paths do not accidentally become public |
| Logging and monitoring failures | Redacted structured security events and alerts | Failed access is observable without leaking credentials |
| Vulnerable components | Maintained dependencies and advisory-driven upgrades | Dependency checks and regression tests accompany fixes |

Use Spring Security test support (`spring-security-test`) and MVC tests with the actual filter chain.
Mock users test authorization; they do not prove real password verification or JWT signature validation.
Add separate authentication/decoder tests and database-backed ownership tests as appropriate.

Minimum scenarios: anonymous caller, authenticated-but-wrong-role, wrong owner/tenant, missing CSRF
token on browser mutations, disallowed CORS origin/preflight, invalid/expired/wrong-audience token,
logout/session behavior, and every configured chain's fallback. Assert response **and absence of
forbidden side effects**. For a deliberately public endpoint, test it without credentials rather
than assuming `permitAll` also suppresses authentication failure for a supplied invalid credential.

## 10. Applied cryptography and token hygiene

### Hashing vs encryption vs encoding

Three operations with three different guarantees — confusing them is a classic audit finding:

| Operation | Reversible? | Needs a key? | Correct use |
|---|---|---|---|
| Encoding (Base64, hex) | Yes, by anyone | No | Transport format only — never a security boundary |
| Hashing (SHA-256, bcrypt, Argon2) | No (one-way) | No | Passwords (adaptive hash), token digests, integrity checks |
| Encryption (AES-GCM, RSA) | Yes, only with the key | Yes | Secrets at rest, payloads you must read back |

"Encrypting" passwords stores them recoverably — a leaked key exposes everyone. Using fast
MD5/SHA-1 for passwords enables GPU brute force; use bcrypt/Argon2 (see §3). Base64 is not
encryption. Double-encoding values breaks signature and lookup comparisons downstream.

### Timing attacks and constant-time comparison

`String.equals()` / `Arrays.equals()` exit at the first differing byte, so runtime leaks the
length of the correctly-guessed prefix. Compare secrets, HMACs, and tokens with
`MessageDigest.isEqual(byte[], byte[])`, which scans every byte. The same principle applies to
authentication responses too coarse to compare bytes: make "unknown user" and "wrong password"
perform equivalent work (e.g. hash a dummy password) so response time cannot enumerate accounts.
Residual leaks remain — input length, JIT effects, and network jitter bound what is measurable;
remote attacks need millions of samples, local ones are practical. See the
[timing-attack incident question](questions.md#production-incident-timing-attack-on-hmac-signature-verification-allows-api-key-forgery).

### Storing API tokens

Issue `keyId.secret` pairs where `keyId` is a public lookup handle and `secret` is ≥128 bits of
`SecureRandom` entropy shown once. Store only `SHA-256(secret)` — a high-entropy secret needs no
salt and no bcrypt (salts break indexable lookup; slowness buys nothing against random input).
Validate by `keyId` lookup + constant-time digest compare, enforce `expiresAt` and scopes, rotate
by issuing a new keyId and revoking the old row. Deliver secrets in headers, never `?api_key=`
query parameters — query strings are persisted in access logs, history, and `Referer` headers.

### Replay prevention

HTTPS protects transit, not re-presentation of a captured valid request. Combine a consumed-nonce
/`jti` cache (shared across replicas, e.g. Redis `SETNX` + TTL) with a timestamp and bounded
clock-skew window — the nonce deduplicates, the timestamp bounds how long a capture stays valid.
Short `exp` limits stolen-token lifetime; DPoP or OAuth mTLS sender-constrains bearer tokens to a
private key so captured tokens cannot be replayed at all. Distinguish from **idempotency keys**,
which let *legitimate clients* safely retry a mutating request exactly once — replay protection
blocks attackers; idempotency enables safe retries.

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
    FCP->>SFC: Test matcher in chain order, take first match
    SFC-->>FCP: Selected chain's filters
    FCP->>AuthFilter: Invoke selected filter sequence
    Note over AuthFilter: Authorization succeeds: continue downstream to servlet / MVC
    AuthFilter-->>FCP: Downstream processing returns
    FCP-->>DFP: Return and clean up security context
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
    AuthManager --> P3{OpaqueTokenAuthenticationProvider}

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
- **`MODE_THREADLOCAL` (Default)**: Bound to the current **Java thread**. A virtual thread has its
  own thread locals, not the authentication of whichever carrier happens to execute it.
- **`MODE_INHERITABLETHREADLOCAL`**: Inherits a context reference at child-thread creation; it is
  not reliable per-task propagation for reused executors and is not an isolation-safe deep copy.
- **`MODE_GLOBAL`**: One JVM-wide context; unsuitable for multi-user server requests.

### Async propagation and cleanup

Submitting work to an executor or `CompletableFuture` does not automatically carry the caller's
identity. Use supported integration such as `DelegatingSecurityContextRunnable`,
`DelegatingSecurityContextExecutor`, or `DelegatingSecurityContextAsyncTaskExecutor` when the worker
really should act as that caller. Capture the intended identity at the right boundary and restore/
clear context in `finally`; Security's wrappers perform scoped setup/cleanup. Do not copy mutable
contexts indiscriminately or change to global/inheritable mode as a blanket fix.

**Example:** Alice submits a task → wrapper establishes Alice for that task → task finishes →
context is cleared/restored before a pooled worker handles Bob. Without propagation, a worker may
be anonymous; without cleanup, identity can leak. These wrappers propagate security context, not
an HTTP request scope or a database transaction. Long-lived background jobs need their own explicit
identity/authorization policy rather than indefinitely retaining a request principal.

The virtual-thread example shows the context setup and cleanup performed around one task.
Use a delegating wrapper for executor tasks so the worker's prior context is restored.

```java
--8<-- "modules/11-spring-security/src/examples/java/lab/springsecurity/questions/Q14SecurityContextVirtualThreads.java:16:37"
```

In reactive applications, security uses Reactor context (`ReactiveSecurityContextHolder`), not the
imperative ThreadLocal strategy described here.

---

### 4. Method Security Pipeline: `AuthorizationManagerBeforeMethodInterceptor`

Spring Security 6+ uses annotation-specific AOP interceptors: before-method interception for
`@PreAuthorize` and enabled `@Secured`/`@RolesAllowed`, after-method interception for
`@PostAuthorize`. The following diagram covers only the pre-authorization path. Throwing an
access-denied exception at a service boundary does not itself write HTTP 403; translation depends
on the calling web/security path.

```mermaid
flowchart TD
    MethodCall[Service Method Invoked] --> Proxy[Spring AOP Proxy]
    Proxy --> Interceptor[AuthorizationManagerBeforeMethodInterceptor]
    Interceptor --> SpEL[Evaluate PreAuthorize Expression via MethodSecurityEvaluationContext]

    SpEL --> ExprCheck{Expression Evaluates to True?}
    ExprCheck -->|Yes| TargetMethod[Proceed to Target Service Method]
    ExprCheck -->|No| AccessDenied["Throw AccessDeniedException; caller boundary translates response"]
```

Providers are selected by their supported authentication-token types; the authentication filter
uses the successful result to establish the context. The provider diagram shows alternative paths,
not a requirement to run password, JWT, and opaque-token verification for every request.

## Related

- [Spring MVC: filters and exception handling](../spring-mvc/concepts.md)
- [Spring Core: proxy boundaries](../spring-core/concepts.md)
- [Security code review](code-review.md)
- [Security production scenarios](production.md)
- [Security tests](tests.md)

# Spring Security Tests

## Security Testing Strategy

The tests below exercise the lab's password encoder, token validator, controller and service
behavior, and audit redaction. For end-to-end authorization, use MockMvc with the actual security
filters and a Spring-managed service proxy. Useful cases include anonymous and wrong-role
requests, invalid bearer tokens, browser POSTs with and without CSRF, CORS preflight, and
denied method calls with no side effects.

## Test Suite Overview

```bash
./gradlew :modules:11-spring-security:test
```

| Test class | Behavior exercised |
|---|---|
| `PasswordEncoderTest` | Password hashing and matching |
| `SafeInvoiceControllerTest` | Controller and service responses to supplied principals |
| `SecurityFilterChainTest` | Public status and admin metrics controller responses |
| `JwtTokenValidatorTest` | Valid, expired, and tampered JWT handling by the lab validator |
| `DocumentMethodSecurityTest` | Document lookup and update through a directly constructed service |
| `CsrfCorsSecurityTest` | Transfer behavior for sufficient and insufficient funds |
| `SpaCsrfFilterChainTest` | Real servlet security chain rejects a cookie-only POST and accepts the matching raw token header |
| `SecurityAuditFilterTest` | Credential redaction |

## Key Test Snippets

### Password hashing and matching

```java
--8<-- "modules/11-spring-security/src/test/java/lab/springsecurity/passwords/PasswordEncoderTest.java"
```

### Invoice ownership checks

```java
--8<-- "modules/11-spring-security/src/test/java/lab/springsecurity/idor/SafeInvoiceControllerTest.java"
```

### Controller responses for public status and admin metrics

```java
--8<-- "modules/11-spring-security/src/test/java/lab/springsecurity/filterchain/SecurityFilterChainTest.java"
```

### JWT signature and expiry checks

```java
--8<-- "modules/11-spring-security/src/test/java/lab/springsecurity/jwt/JwtTokenValidatorTest.java"
```

### Document service behavior

```java
--8<-- "modules/11-spring-security/src/test/java/lab/springsecurity/methodsecurity/DocumentMethodSecurityTest.java"
```

### Funds transfer behavior

```java
--8<-- "modules/11-spring-security/src/test/java/lab/springsecurity/csrf/CsrfCorsSecurityTest.java"
```

### Audit redaction

```java
--8<-- "modules/11-spring-security/src/test/java/lab/springsecurity/sanitization/SecurityAuditFilterTest.java"
```

## Related

- [Solutions](solutions.md)
- [Code Review](code-review.md)
- [Production](production.md)

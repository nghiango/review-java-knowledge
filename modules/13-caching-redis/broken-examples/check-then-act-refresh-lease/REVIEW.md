# Review: Product refresh lease

A service coordinates refreshes of an expensive product cache across application replicas.
A caller requests a lease, refreshes when a token is returned, and releases it afterward.
The configured Redis client has bounded connection/command timeouts.

## Files

- `RefreshLeaseService.java`

## Review task

Review concurrent callers, failures between network calls, lease lifetime, and cleanup after
slow workers resume. Explain which guarantees this design can reasonably provide for cache
refresh work and which guarantees would be needed for authoritative business writes.

Write findings before opening `SOLUTION.md`.

## Verification

Run `./gradlew :modules:13-caching-redis:compileBrokenExamples` on JDK 21.

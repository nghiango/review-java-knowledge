# Module 13 — Caching

This module contains practical implementations, unit tests, and broken code review exercises for
caching architectures, local vs distributed caching, the Spring Cache abstraction,
cache stampede prevention, cache penetration safeguards, multi-tenant key namespacing, and dual-write consistency.

Redis-native capabilities (data structures, leases, Pub/Sub, Streams, cluster, persistence) live
in the separate **[31-redis](../31-redis)** module.

Full theory, concepts, internals diagrams, interview questions, and deep walkthroughs live in the documentation:

👉 **[Caching Documentation](../../docs/topics/caching/index.md)**

## Structure

- `broken-examples/`: Intentionally flawed caching implementations for code review practice
  - `stale-cache-after-update/`: Modifying database entity without invalidating cache
  - `cache-stampede-on-expiry/`: Hot key expiration causing database thundering herd
  - `caching-null-and-exceptions/`: Cache penetration on missing IDs and error caching
  - `missing-tenant-in-cache-key/`: Cross-tenant data leakage due to un-namespaced cache keys
  - `infinite-ttl-memory-leak/`: Unbounded dynamic keys without expiration leading to Redis OOM
  - `dual-write-consistency-ordering/`: Dirty cache writes on transaction rollback
- `src/main/java/lab/caching/`: Production-grade correct implementations
- `src/test/java/lab/caching/`: Fast unit tests
- `src/integrationTest/java/lab/caching/`: Real Redis Testcontainers integration tests
- `src/examples/java/lab/caching/questions/`: Standalone compilable question verification classes

# Module 31 — Redis

Redis as a platform: data structures, expiration and eviction, atomic scripts, distributed
leases/locks, Pub/Sub, Streams, clustering, persistence, and production failure modes.
Split out of module 13 so the caching patterns topic can focus on cache architecture while
this module covers Redis-native capabilities beyond caching.

👉 **[Redis Documentation](../../docs/topics/redis/index.md)**

## Layout

- `broken-examples/`: intentionally flawed implementations for review practice
- `src/main/java/lab/redis/`: Production-grade correct implementations
- `src/test/java/lab/redis/`: Fast unit tests
- `src/integrationTest/java/lab/redis/`: Real Redis Testcontainers integration tests
- `src/examples/java/lab/redis/questions/`: Standalone compilable question verification classes

## Verification

```bash
./gradlew :modules:31-redis:build
./gradlew :modules:31-redis:integrationTest   # requires Docker
./gradlew :modules:31-redis:compileBrokenExamples
./gradlew :modules:31-redis:compileExamples
```

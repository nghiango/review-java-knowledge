# Redis

[Practice Q&A](questions.md#practice-qa) — quick-recall Redis questions.

Redis is an in-memory data platform used far beyond caching: data structures, atomic Lua
scripts, distributed leases, Pub/Sub, Streams, geospatial indexes, counters, and rate limiting.
This topic covers Redis-native capabilities; caching architecture lives in
[Caching](../caching/index.md).

## Architectural Overview

```mermaid
flowchart TD
    App["Spring Boot Application"]
    Redis[("Redis")]
    Lua["Lua Scripts<br/>(atomic check + act)"]
    PubSub["Pub/Sub &amp; Streams"]
    Replica["Replicas / Sentinel / Cluster"]

    App -->|"SET NX PX, INCR, ZADD"| Redis
    App -->|"DefaultRedisScript"| Lua --> Redis
    App -->|"convertAndSend / XADD"| PubSub --> Redis
    Redis --> Replica
```

## Key Invariants

1. **Atomicity Is Per-Command**: individual Redis commands are atomic, but a multi-command
   check-then-act workflow is not — use conditional `SET NX PX`, Lua scripts, or `WATCH`/`MULTI`.
2. **Every Ephemeral Key Has a TTL**: sessions, leases, receipts, and rate-limit windows must
   declare bounded expirations or they leak memory forever.
3. **Owner-Checked Release**: a distributed lease is released only after comparing the owner
   token inside the same atomic script — never unconditional `DEL`.
4. **Big Commands Block Everyone**: command execution is serialized; `KEYS`, large `HGETALL`,
   and slow scripts stall all clients. Use `SCAN`/`UNLINK` and bounded payloads.
5. **Redis Is Not the Source of Truth by Default**: persistence (RDB/AOF) and replication are
   asynchronous — authoritative business invariants belong in transactional storage.

## Module Topics

| Section | Focus |
|---|---|
| [Concepts](concepts.md) | Data structures, check-then-act, 11 use cases with Spring code, eviction policies, internals |
| [Interview Questions](questions.md) | Data structures, serialization, TTL, locks, pipelines, cluster, persistence, and incidents |
| [Code Review](code-review.md) | Broken check-then-act lease implementation for review practice |
| [Solutions](solutions.md) | Conditional `SET` + Lua compare-and-delete implementation with trade-offs |
| [Tests](tests.md) | Testcontainers Redis integration tests for real command semantics |
| [Production](production.md) | Memory sizing, `SLOWLOG`, big keys, Lettuce tuning, and incident remediation |
| [Exercises](exercises.md) | Atomic sliding-window rate limiter with Lua sorted sets |

## Related Modules

- [Caching](../caching/index.md) — cache patterns, failure modes, and Spring Cache using Redis as L2
- [Concurrency](../concurrency/index.md) — single-threaded event loop and lock-free atomicity concepts
- [Kafka](../kafka/index.md) — comparing Redis Pub/Sub and Streams with a durable log broker

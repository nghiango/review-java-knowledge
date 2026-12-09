# Review: Slow Redis operations

A maintenance service cleans up stale sessions, exports a security blacklist, and rebuilds a
daily leaderboard from per-user score keys. It runs on a shared Redis instance that also serves
user-facing traffic. Review how each command behaves as the keyspace grows to millions of keys
and the blacklist grows to hundreds of thousands of members.

## Files

- `SessionCleanupService.java`

## Review task

Review command complexity on the serialized event loop, network round-trip count per
operation, memory reclamation behavior for large keys, Lua script cost, and Redis Cluster
compatibility. Write findings before opening `SOLUTION.md`.

## Verification

Run `./gradlew :modules:31-redis:compileBrokenExamples` on JDK 21.

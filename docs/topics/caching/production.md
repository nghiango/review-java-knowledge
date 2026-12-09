# Caching in Production

Cache-specific operational concerns. Redis server operations (memory sizing, `SLOWLOG`, big
keys, Lettuce tuning) are covered in [Redis in Production](../redis/production.md).

---

## 1. Production Caching Checklist

- [ ] Every cached key has an explicit finite TTL; zero immortal keys without TTL.
- [ ] Expiration TTLs include randomized jitter (+/- 10–20%) to prevent simultaneous cache avalanches.
- [ ] Single-flight locking or probabilistic early refresh enabled on hot keys (anti-stampede).
- [ ] Multi-tenant caches strictly namespace keys by tenant ID (`tenant:{id}:{resource}`).
- [ ] Cache penetration protected via short-lived sentinel null caching or Bloom filter screening.
- [ ] Cache mutations inside `@Transactional` methods deferred to `afterCommit` synchronization.
- [ ] L1 (local) caches bounded by size/weight with a documented coherence contract when L2 is shared.
- [ ] Metric alerts for per-tier hit rate, loader latency, concurrent loads, eviction causes, and invalidation lag.

## 2. Cache-Specific Incidents

| Incident Symptom | Root Cause | Remediation |
|---|---|---|
| Periodic DB load spikes at fixed intervals | Synchronized TTL expiry across keys | TTL jitter; staggered refresh-ahead |
| Sudden DB connection pool exhaustion | Hot key expiry + uncoalesced misses (stampede) | Single-flight loader, stale-while-revalidate, admission limits |
| Stale data surviving deployments | L1 per-pod caches diverge, no invalidation fan-out | Broadcast invalidation channel, versioned keys, TTL floor |
| Cross-tenant data visible in responses | Shared cache key without tenant scope | Compound keys with tenant + schema version; review key generation |

## Related

- [Redis in Production](../redis/production.md)
- [Caching concepts](concepts.md)

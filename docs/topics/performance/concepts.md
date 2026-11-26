# Performance Concepts

## Latency, throughput, and percentiles

Latency describes one operation; throughput describes completed work per unit time. Always report
the workload and concurrency beside them. Averages conceal skew, so service objectives normally use
p50, p95, p99, and a maximum or timeout rate. Percentiles from different instances cannot be
averaged; aggregate histogram buckets instead.

## Utilization and saturation

Utilization says how busy a resource is. Saturation says whether work is waiting. CPU near 100%, a
nonempty executor queue, Hikari pending callers, or database lock waits are saturation signals.
Latency rises sharply near a resource's service limit because queue time compounds.

## Capacity and Little's Law

For a stable system, average in-flight work is approximately throughput multiplied by average time:
`L = λW`. At 200 requests/second and 50 ms service time, about 10 requests are in flight. This is a
starting model, then bursts, tail latency, headroom, and downstream limits must be measured.

## Resource budgets

A local setting participates in a global budget. If PostgreSQL permits 100 connections, 10 are
reserved, and six replicas run, each replica cannot safely configure 50 connections. Queue and pool
sizes also need timeouts, rejection behavior, and metrics.

## Experimental method

1. State the user symptom and service objective.
2. Capture a baseline with a representative workload.
3. Find the saturated resource using metrics and a profile.
4. Change one mechanism.
5. repeat the same workload and compare distributions, errors, and resource use.

Microbenchmarks answer narrow code questions. End-to-end load tests answer system questions. Neither
substitutes for production telemetry.


## Internals

### Queues and tail latency

When arrivals approach service capacity, work waits before it runs. An unbounded queue preserves
acceptance while destroying deadlines. A bounded queue makes overload visible through rejection,
which lets upstream systems shed work or retry within a budget.

### HikariCP

Connections are concurrency permits for the database. A larger pool cannot make a saturated DB
faster; it can increase lock contention and memory. Inspect active, idle, pending, acquisition time,
transaction duration, and DB CPU together. Low DB CPU plus a full pool often means connections are
held during remote calls or blocked on locks.

### Executor sizing

CPU-bound work starts near the processor count. Work that blocks can use more workers, estimated as
`processors × (1 + wait/service)`, then validated. Queue capacity controls admitted latency and
memory. Virtual threads reduce thread-management cost for blocking code but do not increase DB,
socket, or CPU capacity.

### Allocation and GC

Allocation rate determines how often young collections occur. Live-set size and promotion determine
old-generation pressure. JFR allocation samples identify allocating call paths; GC logs show pause,
frequency, and cause. Escape analysis may remove some allocations after warmup, so source inspection
alone is insufficient.

### Locks and striped counters

A single monitor creates a serialization point even when keys are independent. `LongAdder` spreads
updates across cells and combines them on read. It improves contended counters but its sum is not a
linearizable snapshot during concurrent updates.

### JMH and profiling

JMH supplies warmup, forks, state scopes, and result consumption to reduce common benchmark errors.
Use it for isolated mechanisms. Use JFR or async-profiler with a controlled application load to
connect CPU, allocation, locks, and wall-clock behavior to the real request path.


## Related

- [Production diagnostics](production.md)
- [Observability concepts](../observability/concepts.md)

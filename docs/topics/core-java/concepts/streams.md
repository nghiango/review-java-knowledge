## Streams

A stream describes a pipeline; it does not store data. Intermediate operations are lazy and a
terminal operation drives traversal. Stateless operations handle each element independently;
stateful operations such as `sorted` and `distinct` may buffer or create barriers. Short-circuiting
can avoid full traversal.

Keep pipelines non-interfering and stateless. Collect through framework collectors rather than
mutating external containers. Parallel streams are useful only for sufficiently large, splittable,
CPU-bound, side-effect-free work after measurement; they are a poor default for blocking I/O or
request-path work sharing the common pool.

### Stream execution

Pipeline construction links stages; it does not traverse the source. The terminal operation builds
a sink chain and pulls elements through fused stateless stages. Stateful stages may buffer before
downstream processing. Short-circuiting propagates cancellation when the source supports it.

```mermaid
flowchart LR
    S[Source] --> I1[filter lazy]
    I1 --> I2[map lazy]
    I2 --> ST[sorted stateful buffer]
    ST --> T[terminal operation]
    T -. drives traversal .-> S
```

Parallel execution recursively splits a spliterator into ForkJoin tasks. Performance depends on
splitting cost, element cost, merge cost, ordering constraints and common-pool contention. Parallel
does not make stateful side effects thread-safe.

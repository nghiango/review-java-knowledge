## Streams

A stream describes a pipeline; it does not store data. Intermediate operations are lazy and a
terminal operation drives traversal. Stateless operations handle each element independently;
stateful operations such as `sorted` and `distinct` may buffer or create barriers. Short-circuiting
can avoid full traversal.

Keep pipelines non-interfering and stateless. Collect through framework collectors rather than
mutating external containers. Parallel streams are useful only for sufficiently large, splittable,
CPU-bound, side-effect-free work after measurement; they are a poor default for blocking I/O or
request-path work sharing the common pool.

### Creating streams

```java
List<String> names = List.of("a", "b", "c");

names.stream();                    // from a collection
Arrays.stream(new int[]{1, 2});    // from an array
Stream.of("x", "y");               // varargs
Stream.iterate(0, n -> n + 2);     // infinite — needs limit()
Stream.generate(Math::random);     // infinite — needs limit()
IntStream.range(0, 10);            // primitive, excludes 10
Files.lines(path);                 // IO-backed — must be closed
```

A stream can be consumed **once**. Reusing it throws `IllegalStateException: stream has already
been operated upon or closed` — create a new stream from the source instead of storing the stream.

### Intermediate vs terminal operations

| Intermediate (lazy, return a stream) | Terminal (drive traversal) |
| --- | --- |
| `filter`, `map`, `flatMap`, `peek` | `forEach`, `forEachOrdered` |
| `sorted`, `distinct` (stateful) | `collect`, `reduce`, `count` |
| `limit`, `skip`, `takeWhile`, `dropWhile` | `findFirst`, `findAny` (short-circuit) |
| `mapToInt`, `mapToObj`, `boxed` | `anyMatch`, `allMatch`, `noneMatch` (short-circuit) |
| `parallel`, `sequential`, `unordered` | `min`, `max`, `toArray` |

Nothing runs until a terminal operation is invoked:

```java
Stream<String> s = names.stream()
    .filter(n -> {
        System.out.println("filtering " + n); // never printed
        return true;
    });
// no terminal operation — the stream is never traversed
```

`map` transforms each element; `flatMap` transforms each element into a stream and flattens the
result — the standard answer to "I have a `Stream<Stream<T>>`":

```java
orders.stream()
      .flatMap(order -> order.lines().stream())
      .map(Line::sku)
      .distinct()
      .toList();
```

`toList()` (Java 16+) returns an unmodifiable list — prefer it over
`collect(Collectors.toList())` when mutability is not needed.

Order cheap, selective stages first: `filter` before an expensive `map` reduces the work the map
performs, and `distinct`/`sorted` earlier shrink downstream buffers. Reordering can change results
when lambdas have side effects — one more reason to keep them stateless.

### Short-circuiting

`limit`, `findFirst`, `findAny` and the `*Match` terminals can stop traversal early when the source
supports it. `takeWhile`/`dropWhile` (Java 9) are ordered-aware alternatives to `filter` for
sorted/prefix data:

```java
boolean overdue = invoices.stream()
    .filter(i -> !i.paid())
    .anyMatch(i -> i.dueDate().isBefore(today)); // stops at first match
```

### Collectors

`collect` delegates the accumulation to a `Collector`; the common ones cover most needs:

| Collector | Produces | Example use |
| --- | --- | --- |
| `toList`, `toSet`, `toUnmodifiableList` | Collection | Default materialization |
| `toMap(k, v, merge)` | Map | Key collisions need a merge function |
| `joining(", ")` | String | CSV-style rendering |
| `groupingBy(f)` | `Map<K, List<T>>` | Bucket by attribute |
| `partitioningBy(p)` | `Map<Boolean, List<T>>` | Two-bucket split |
| `counting`, `summingInt`, `averagingDouble`, `summarizingInt` | Statistics | Aggregates |
| `mapping`, `filtering`, `flatMapping` | Downstream | Compose inside grouping |
| `teeing` (Java 12) | Any | Two collectors, one pass |

```java
Map<String, Long> counts = orders.stream()
    .collect(Collectors.groupingBy(Order::region, Collectors.counting()));

record Totals(long count, double sum) {}
Totals t = orders.stream().collect(Collectors.teeing(
    Collectors.counting(),
    Collectors.summingDouble(Order::total),
    Totals::new));
```

`toMap` throws on duplicate keys — reach for `groupingBy` or an explicit merge function instead.
`groupingByConcurrent`/`toConcurrentMap` are the parallel-pipeline variants — they trade ordering
guarantees for a `ConcurrentMap`.

Useful extras: `collectingAndThen` wraps a result (e.g. `Collections::unmodifiableList`), and
`maxBy`/`minBy` pick an element by a `Comparator` — cleaner than `sorted().findFirst()` because it
is a single-pass, non-buffering terminal.

### Encounter order

A stream has an *encounter order* when the source defines one (lists — yes; `HashSet` — no).
Terminals differ in how much they respect it:

- `findFirst` returns the first element **in encounter order**; `findAny` returns any element and
  is cheaper under `parallel()` because it does not coordinate for order.
- `forEachOrdered` processes in encounter order even when parallel; `forEach` may process in
  whatever order the pool delivers — faster, but order is undefined.
- `unordered()` drops the ordering constraint up front, which makes parallel `distinct`, `limit`
  and `groupingBy` cheaper. Only pay for order when the output needs it.

### Java 9+ additions worth knowing

```java
Stream.ofNullable(maybeNull);                        // empty or single-element stream
Stream.iterate(0, i -> i < 10, i -> i + 2);          // bounded iterate — a for-loop as a stream
Optional.of("x").stream();                           // Optional -> Stream, for flatMap chains

// flatten Optional-returning lookups without filtering noise
names.stream()
     .map(this::findByName)        // Optional<Account>
     .flatMap(Optional::stream)
     .toList();
```

`mapMulti` (Java 16) expands one element into many without allocating a `Stream` per element —
the allocation-free alternative to `flatMap(e -> Stream.of(...))` for small expansions:

```java
orders.stream()
      .<Line>mapMulti((order, out) -> order.lines().forEach(out::accept))
      .toList();
```

`IntStream.range(0, 10)` excludes the end; `rangeClosed(0, 10)` includes it — a classic off-by-one
interview trap.

### reduce vs collect

`reduce` folds elements into a single immutable value with an identity, accumulator and (for
parallel) combiner. `collect` accumulates into a **mutable** container. Using `reduce` to build a
list allocates a new container per element — use `collect`.

```java
int total = quantities.stream().reduce(0, Integer::sum);
```

`min`, `max`, `findFirst`, `findAny` and the no-identity `reduce` return `Optional` — handle the
empty-stream case rather than calling `get()`.

### Primitive streams

`IntStream`, `LongStream` and `DoubleStream` avoid boxing and add numeric terminals (`sum`,
`average`, `summaryStatistics`, `range`, `mapToObj`, `boxed`). Boxing `Stream<Integer>` for
arithmetic costs an object per element — material for hot paths, noise elsewhere.

### Side effects and non-interference

Lambda parameters should be stateless and must not mutate the source or shared state during
traversal:

```java
// Broken: mutating shared state from a pipeline — the review target
// docs/topics/core-java/code-review.md#stream-and-parallel-side-effects
List<String> seen = new ArrayList<>();
names.stream().forEach(n -> seen.add(n)); // racy under parallel(); order undefined

// Correct: let the collector own the container
List<String> seen2 = names.stream().toList();
```

`peek` exists for debugging, not business logic — it may be skipped entirely when the terminal can
short-circuit or elide stages (e.g. `count()` on a sized pipeline).

### Exceptions in stream pipelines

An exception thrown inside a stream operation aborts the whole pipeline — there is no per-element
`catch` on the stream itself. Exception handling must live **inside** the lambda (or a method it
delegates to), or the pipeline must be restructured.

#### Checked exceptions in lambdas

`Function`, `Predicate` and friends declare no checked exceptions, so this does not compile:

```java
uris.stream().map(u -> new URI(u).toURL()); // URISyntaxException is checked — won't compile
```

Handle it inside the lambda, or delegate to a method that wraps it:

```java
uris.stream()
    .map(u -> {
        try {
            return new URI(u).toURL();
        } catch (URISyntaxException | MalformedURLException e) {
            throw new InvalidUriException(u, e); // unchecked domain exception, element attached
        }
    })
    .toList();
```

Wrapping in a domain unchecked exception that carries the offending element preserves debugging
context — the default `RuntimeException(e)` loses which element failed.

#### The throwing-functional-interface adapter

When lambdas get noisy, declare a variant of `Function` that may throw, plus a static adapter that
converts it back into a plain `Function` by rethrowing as unchecked:

```java
@FunctionalInterface
interface ThrowingFunction<T, R> {
    R apply(T t) throws Exception;

    static <T, R> Function<T, R> unchecked(ThrowingFunction<T, R> f) {
        return t -> {
            try {
                return f.apply(t);
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        };
    }
}

uris.stream()
    .map(ThrowingFunction.unchecked(u -> new URI(u).toURL()))
    .toList();
```

This keeps the lambda clean at the cost of one extra type and adapter — the exception still
surfaces as unchecked at runtime, so pair it with a domain wrapper when the element context
matters. Libraries like Vavr (`Try`, `API.unchecked`) package the same idea; rolling your own is
usually enough and keeps the dependency list clean.

#### The full option space

| Approach | Best when |
| --- | --- |
| try/catch inside the lambda | One-off handling, context-rich wrap |
| Extract a wrapping method (`this::toUrlQuietly`) | Same wrap, but reused across pipelines |
| Result type + `partitioningBy` | Bad elements are expected, not fatal |
| Catch around the terminal | Fail-fast batch semantics are acceptable |
| `ThrowingFunction` adapter | Many throwing lambdas, want clean pipelines |
| Sneaky throws | Never — hides the throw from the compiler |
| Plain `for` loop | Exception handling dominates the pipeline |

#### Failing one element without failing the pipeline

When bad input should be skipped or reported rather than abort the batch, return a result type
instead of throwing:

```java
record Parsed(URL url, String raw, String error) {}

List<Parsed> results = raws.stream()
    .map(raw -> {
        try {
            return new Parsed(new URI(raw).toURL(), raw, null);
        } catch (URISyntaxException | MalformedURLException e) {
            return new Parsed(null, raw, e.getMessage());
        }
    })
    .toList();

Map<Boolean, List<Parsed>> byOutcome = results.stream()
    .collect(Collectors.partitioningBy(p -> p.url() != null));
```

`partitioningBy` (or a `groupingBy` on an outcome enum) then separates successes from failures —
the standard "process what you can, report the rest" pattern.

#### Catching around the terminal

Wrapping the whole pipeline in `try/catch` catches the first failure only, and for parallel
pipelines exceptions may arrive wrapped or from a worker thread — catch the domain exception and
read the attached element:

```java
try {
    return ids.stream().map(this::loadOrThrow).toList();
} catch (OrderLoadException e) {
    throw new BatchLoadException("failed on order " + e.orderId(), e);
}
```

#### Sneaky throws and other traps

- Generic `throwAs`/`sneakyThrow` helpers erase the checked type for the compiler but still throw
  it at runtime — callers can't `catch (IOException e)` reliably, and the element context is lost.
  Don't use them.
- Exceptions in a `peek`/`forEachOrdered` stage follow the same abort rule; they are not "safer".
- `try-with-resources` around the stream still works normally — a runtime exception inside the
  pipeline propagates after the `close()` of an IO-backed source.
- When exception handling is the dominant logic, a plain `for` loop is often clearer than fighting
  the pipeline — streams are not a universal replacement for iteration.

### Closing streams

Most streams need no closing, but IO-backed sources hold resources — `Files.lines`, `Files.walk`,
`Files.list`, `JdbcTemplate.queryForStream` must run in try-with-resources, or the file handle /
connection leaks.

### Parallel streams

`parallel()` runs the pipeline on the shared `ForkJoinPool.commonPool`. It pays off only when the
source splits cheaply (`ArrayList`, `IntStream.range` — not `LinkedList`, `Stream.iterate`, or
blocking I/O), the per-element work is CPU-bound and substantial, and there is no shared mutable
state.

The common pool is JVM-wide: a slow parallel task starves every other parallel stream in the
process — including libraries you do not control. Size it with `-Djava.util.concurrent.ForkJoinPool.common.parallelism`, or submit the pipeline to a dedicated pool to isolate it.
See the [stream and parallel side-effects review](code-review.md#stream-and-parallel-side-effects)
and the [parallel-stream starvation scenario](questions.md#3-a-parallel-stream-calls-a-pricing-api-and-throughput-collapses-redesign-it).

### Stream execution

Pipeline construction links stages; it does not traverse the source. The terminal operation builds
a sink chain and pulls elements through fused stateless stages. Stateful stages may buffer before
downstream processing. Short-circuiting propagates cancellation when the source supports it.

Traversal is **element-wise, not stage-wise**: each element runs through the whole fused chain
before the next element starts. Stateless stages do not produce intermediate collections.

```java
names.stream()
     .filter(n -> n.startsWith("a"))
     .map(String::toUpperCase)
     .forEach(System.out::println);

// "a"  -> filter -> map -> println   (traverses the full chain)
// "bb" -> filter (dropped)           (dies at the filter)
// "cc" -> filter -> map -> println
```

Stateful stages act as barriers between these fused runs — `sorted` must drain every upstream
element into a buffer before pushing anything downstream — and short-circuiting terminals can
cancel upstream traversal entirely, so some elements may never enter the chain.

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

### Model interview answer

A stream is a lazily evaluated pipeline over a source: intermediate operations build the plan and a
terminal operation drives traversal. I distinguish stateless stages, which fuse and stream through
element by element, from stateful ones like `sorted` or `distinct`, which may buffer and act as a
barrier — and from short-circuiting operations, which can stop traversal early.

I default to sequential streams, keep lambdas stateless and non-interfering, and use collectors
rather than mutating outside containers. For aggregation I use `groupingBy`/`partitioningBy` or
`teeing` for multi-metric passes, and primitive streams when boxing is measurable. Parallel streams
are a measured optimization for large, splittable, CPU-bound work — never for blocking I/O or
request paths sharing the common ForkJoinPool.

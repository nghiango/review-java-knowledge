# Core Java Delta — Interview Questions

!!! info "Delta from baseline"
    Unchanged: Java 21 core questions → [baseline Core Java questions](../../../topics/core-java/questions.md)
    Changed: virtual-thread locking guidance
    New: gatherers (built-in, `mapConcurrent`, custom), flexible constructor bodies, unnamed
    variables, primitive patterns, scoped values

Answers are collapsed. Reason from prose first, then open the example.

## Concept coverage map

This maps each substantive heading in [concepts.md](concepts.md) to its primary interview
question(s). It covers interview-level understanding of the **delta** only; anything the
baseline already teaches lives in the [baseline matrix](../../../topics/core-java/questions.md#concept-coverage-map).

**Before this expansion:** 11 headings were mapped. 7 were covered, 3 partial and 1 missing.
Seven new questions (Q14–Q20), each with its own runnable example, cover the partial and missing
rows. They also cover the gatherer migration and its failure mode.

??? note "Expand the concept-to-question matrix"

    | Concept subsection | Before | Question to study now |
    |---|---|---|
    | [Stream gatherers](concepts.md#stream-gatherers) | Partial | [What `gather` adds](#q01) · [`mapConcurrent`](#q14) · [When to use each built-in gatherer](#q05) |
    | [Stream gatherers — tail-batch failure](concepts.md#stream-gatherers) | Missing | [Migrating batching loops](#q19) · [Missing export rows](#q20) |
    | [Flexible constructor bodies](concepts.md#flexible-constructor-bodies) | Covered | [What flexible constructor bodies allow](#q02) |
    | [Unnamed variables and patterns](concepts.md#unnamed-variables-and-patterns) | Covered | [What unnamed variables are for](#q03) |
    | [Primitive types in patterns](concepts.md#primitive-types-in-patterns) | Covered | [Primitive patterns](#q04) · [Narrowing after a match](#q08) · [Safe primitive matching](#q11) |
    | [`synchronized` no longer pins virtual threads](concepts.md#synchronized-no-longer-pins-virtual-threads) | Covered | [Pinning on Java 25](#q06) · [Retiring pinning workarounds](#q09) · [Leaked `ReentrantLock`](#q12) · [Stuck subsystem](#q13) |
    | [Scoped values](concepts.md#scoped-values) | Covered | [Scoped values vs `ThreadLocal`](#q10) |
    | [How a gatherer plugs into a stream](concepts.md#how-a-gatherer-plugs-into-a-stream) | Partial | [Custom gatherer and its finisher](#q16) |
    | [How flexible constructor bodies compile](concepts.md#how-flexible-constructor-bodies-compile) | Partial | [Assigning fields before `super(...)`](#q15) |
    | [Exact conversions in primitive patterns](concepts.md#exact-conversions-in-primitive-patterns) | Covered | [Primitive patterns and `null`](#q07) |
    | [How `synchronized` stops pinning](concepts.md#how-synchronized-stops-pinning) | Covered | [Pinning on Java 25](#q06) |
    | [Scoped value inheritance](concepts.md#scoped-value-inheritance) | Missing | [Nested rebinding](#q17) · [Which threads inherit a binding](#q18) |

<!-- --8<-- [start:basic] -->
## Basic

### What does `Stream::gather` add that `map` and `filter` cannot? { #q01 }

??? question "Reveal answer"

    **Short Answer:** `gather` adds a **stateful intermediate operation**. `map` is one-in-one-out
    and `filter` is one-in-zero-or-one-out; a gatherer can buffer elements and emit zero, one or
    many results — windowing, folding and scanning without collecting the stream first.

    See [Stream gatherers](concepts.md#stream-gatherers).

    ??? example "Example"
        ```java
        --8<-- "tracks/java25-boot4/modules/01-core-java/src/examples/java/lab/java25boot4/corejava/questions/Q01StreamGatherersWindowFixedExample.java"
        ```

### What do flexible constructor bodies allow? { #q02 }

??? question "Reveal answer"

    **Short Answer:** Statements **before** `super(...)`. A constructor can validate and normalise
    its arguments and throw before the superclass constructor runs, so an invalid object is never
    partially constructed.

    See [Flexible constructor bodies](concepts.md#flexible-constructor-bodies).

    ??? example "Example"
        ```java
        --8<-- "tracks/java25-boot4/modules/01-core-java/src/examples/java/lab/java25boot4/corejava/questions/Q02FlexibleConstructorBodiesExample.java"
        ```

### What are unnamed variables for? { #q03 }

??? question "Reveal answer"

    **Short Answer:** `_` declares a value you must name but do not use — loop variables, `catch`
    parameters, lambda parameters and unused pattern components. It states intent instead of
    inventing an `ignored` name.

    See [Unnamed variables and patterns](concepts.md#unnamed-variables-and-patterns).

    ??? example "Example"
        ```java
        --8<-- "tracks/java25-boot4/modules/01-core-java/src/examples/java/lab/java25boot4/corejava/questions/Q03UnnamedVariablesAndPatternsExample.java"
        ```

### Can you pattern-match a primitive type in `instanceof` and `switch`? { #q04 }

??? question "Reveal answer"

    **Short Answer:** Yes — but it is a **preview** feature on Java 25, so it needs
    `--enable-preview`. A primitive pattern matches by **exact conversion** and removes the
    `instanceof Integer` plus cast boilerplate.

    See [Primitive types in patterns](concepts.md#primitive-types-in-patterns).

    ??? example "Example"
        ```java
        --8<-- "tracks/java25-boot4/modules/01-core-java/src/examples/java/lab/java25boot4/corejava/questions/Q04PrimitiveTypesInPatternsExample.java"
        ```

### What does `Gatherers.mapConcurrent` do, and does it keep stream order? { #q14 }

??? question "Reveal answer"

    **Short Answer:** It runs the mapping function on **virtual threads**, with at most `n` calls
    in flight at once, and it **keeps encounter order**. A slow first element holds back the
    elements after it until it finishes. Use it for bounded parallel I/O inside one stream,
    without a hand-managed executor.

    See [Stream gatherers](concepts.md#stream-gatherers) and
    [How a gatherer plugs into a stream](concepts.md#how-a-gatherer-plugs-into-a-stream).

    ??? example "Example"
        ```java
        --8<-- "tracks/java25-boot4/modules/01-core-java/src/examples/java/lab/java25boot4/corejava/questions/Q14MapConcurrentExample.java"
        ```

<!-- --8<-- [end:basic] -->

<!-- --8<-- [start:intermediate] -->
## Intermediate

### `windowFixed`, `windowSliding`, `scan` and `fold` — when do you use each? { #q05 }

??? question "Reveal answer"

    **Short Answer:** `windowFixed(n)` produces non-overlapping batches (batch writes);
    `windowSliding(n)` produces overlapping windows (moving averages); `scan` emits a running
    accumulation after every element; `fold` emits a single final value.

    **Internal Mechanism:** all four are gatherers. Each keeps private state in the gatherer's
    initializer, pushes results from its integrator, and `windowFixed`/`fold` use the **finisher** to
    emit trailing state when the stream ends — which is why the last partial batch is not lost.

    **Common Mistake:** re-implementing batching with a hand-written loop and dropping the final
    partial window, or using `windowSliding` where non-overlapping batches were intended.

    See [Stream gatherers](concepts.md#stream-gatherers).

    ??? example "Example"
        ```java
        --8<-- "tracks/java25-boot4/modules/01-core-java/src/examples/java/lab/java25boot4/corejava/questions/Q05StreamGatherersSlidingAndScanExample.java"
        ```

### Does `synchronized` still pin a carrier thread on Java 25? { #q06 }

??? question "Reveal answer"

    **Short Answer:** **No.** Since Java 24 a virtual thread that blocks inside `synchronized`
    unmounts normally, so the carrier is released. The Java 21 workaround — rewriting every monitor
    into `ReentrantLock` — is obsolete.

    **Internal Mechanism:** `ObjectMonitor` ownership was reworked so it follows the *virtual*
    thread, not the carrier. Blocking on a monitor no longer prevents unmounting.

    **Common Mistake:** keeping the workaround "to be safe". A `ReentrantLock` without a `finally`
    release leaks the lock on the exception path — a permanent outage where pinning was a
    performance risk.

    See [How `synchronized` stops pinning](concepts.md#how-synchronized-stops-pinning).

    ??? example "Example"
        ```java
        --8<-- "tracks/java25-boot4/modules/01-core-java/src/examples/java/lab/java25boot4/corejava/questions/Q06SynchronizedVirtualThreadUnpinningExample.java"
        ```

### Do primitive patterns match `null`? { #q07 }

??? question "Reveal answer"

    **Short Answer:** **No.** A primitive pattern requires an exact conversion, and `null` cannot be
    converted to a primitive. A `switch` over a possibly-null value needs an explicit `case null`.

    **Internal Mechanism:** the pattern is evaluated against the boxed value. With no value to
    unbox, there is nothing to convert, so the case does not match and evaluation falls through.

    **Common Mistake:** omitting `case null` and getting a `NullPointerException` from an
    exhaustively-looking `switch`.

    See [Exact conversions in primitive patterns](concepts.md#exact-conversions-in-primitive-patterns).

    ??? example "Example"
        ```java
        --8<-- "tracks/java25-boot4/modules/01-core-java/src/examples/java/lab/java25boot4/corejava/questions/Q07PrimitivePatternNullSafetyExample.java"
        ```

### What happens when a primitive pattern is followed by a narrowing cast? { #q08 }

??? question "Reveal answer"

    **Short Answer:** The value is **silently truncated**. The pattern proved the value is an `int`;
    it proved nothing about the range, so `(byte) 300` becomes `44` with no warning and no
    exception.

    **Internal Mechanism:** narrowing primitive conversion is defined to keep the low-order bits.
    Nothing in the pattern mechanism checks bounds.

    **Common Mistake:** assuming a successful pattern match validates the value, and letting a
    corrupt metric reach a database.

    See [Primitive types in patterns](concepts.md#primitive-types-in-patterns).

    ??? example "Example"
        ```java
        --8<-- "tracks/java25-boot4/modules/01-core-java/src/examples/java/lab/java25boot4/corejava/questions/Q08PrimitivePatternNarrowingExample.java"
        ```

### A superclass constructor calls an overridable method. Why does the subclass see `0`, and what changes on Java 25? { #q15 }

??? question "Reveal answer"

    **Short Answer:** Before Java 25, subclass fields were assigned only **after** `super(...)`
    returned. An overridden method called from the parent constructor therefore read their
    default values (`0`, `null`). Java 25 lets the constructor **assign** its own fields
    before `super(...)`, so the override sees real values.

    **Internal Mechanism:** the code before `super(...)` is the constructor *prologue*. In the
    prologue the object is treated as uninitialised. You may compute values, throw, and assign
    fields declared in this class that have no initializer. You may **not** read `this` or
    call instance methods. Assignment is allowed because it cannot observe half-built state.
    Reads are rejected at compile time.

    **Common Mistake:** treating early assignment as permission to do *anything* before
    `super(...)`. Reading a field or calling `this.describe()` in the prologue does not compile.
    A parent constructor that calls overridable methods is still a design smell. Early
    assignment only makes it safe for fields you set first.

    See [How flexible constructor bodies compile](concepts.md#how-flexible-constructor-bodies-compile).

    ??? example "Example"
        ```java
        --8<-- "tracks/java25-boot4/modules/01-core-java/src/examples/java/lab/java25boot4/corejava/questions/Q15EarlyFieldAssignmentExample.java"
        ```

### How do you write a custom gatherer, and why does the finisher matter? { #q16 }

??? question "Reveal answer"

    **Short Answer:** Build it with `Gatherer.ofSequential(initializer, integrator, finisher)`.
    The initializer creates per-stream state, and the integrator consumes each element and may
    push results downstream. The **finisher** runs once at end of stream. It must emit any
    buffered state, or the last partial batch is lost.

    **Internal Mechanism:** the integrator only sees elements, never the end of the stream. A
    batch that has not reached its threshold is still sitting in the state object. The finisher
    is the only callback that runs after the last element. `Integrator.ofGreedy` tells the
    stream the gatherer never short-circuits, which allows some optimisations.

    **Common Mistake:** omitting the finisher, or making it conditional. Test inputs whose size
    is an exact multiple of the batch size still pass. Real inputs lose their tail without any
    error.

    See [How a gatherer plugs into a stream](concepts.md#how-a-gatherer-plugs-into-a-stream).

    ??? example "Example"
        ```java
        --8<-- "tracks/java25-boot4/modules/01-core-java/src/examples/java/lab/java25boot4/corejava/questions/Q16CustomGathererFinisherExample.java"
        ```

### What does a callee see when a scoped value is rebound inside an existing binding? { #q17 }

??? question "Reveal answer"

    **Short Answer:** The **inner** value, but only for the extent of the inner `run`/`call`.
    When the inner scope exits, the outer binding is visible again. Outside every scope,
    `get()` throws `NoSuchElementException`, while `orElse` and `isBound()` let you check safely.

    **Internal Mechanism:** bindings form a stack that follows the code's structure.
    `ScopedValue.where(k, v).run(op)` pushes a binding for `op` and pops it when `op` returns or
    throws. No `set` or `remove()` exists, so a callee cannot change what its caller sees.

    **Common Mistake:** expecting a nested rebinding to "update" the value for code that runs
    later in the outer scope. That is `ThreadLocal.set` thinking. Shadowing is temporary by
    design.

    See [Scoped value inheritance](concepts.md#scoped-value-inheritance).

    ??? example "Example"
        ```java
        --8<-- "tracks/java25-boot4/modules/01-core-java/src/examples/java/lab/java25boot4/corejava/questions/Q17NestedScopedValueRebindingExample.java"
        ```

### Does a task submitted to an executor see the caller's scoped-value binding? { #q18 }

??? question "Reveal answer"

    **Short Answer:** **No.** Only forks of a `StructuredTaskScope` inherit bindings, and that
    API is still a **preview** on Java 25. A thread or executor task started inside the scope
    starts unbound, so you must capture the value and rebind it inside the task.

    **Internal Mechanism:** inheritance is safe only when the child's lifetime is contained in
    the parent's scope. `StructuredTaskScope` guarantees that: forks are joined before the scope
    closes. An executor makes no such promise, because its task may outlive the binding. The
    runtime therefore does not propagate the binding.

    **Common Mistake:** migrating `ThreadLocal`/MDC context to `ScopedValue` and assuming async
    work still sees it. Logs written from executor tasks then lose their request id.

    See [Scoped value inheritance](concepts.md#scoped-value-inheritance).

    ??? example "Example"
        ```java
        --8<-- "tracks/java25-boot4/modules/01-core-java/src/examples/java/lab/java25boot4/corejava/questions/Q18ScopedValueThreadInheritanceExample.java"
        ```

<!-- --8<-- [end:intermediate] -->

<!-- --8<-- [start:senior] -->
## Senior

### You are upgrading a Java 21 service to Java 25. How do you retire the pinning workarounds? { #q09 }

??? question "Reveal answer"

    **Short Answer:** Treat the removal as **migration work**, not cleanup. Identify every lock that
    exists only to avoid pinning, confirm it does not need `tryLock`/fairness/conditions, then
    replace it with `synchronized` or an atomic — and verify under virtual-thread load.

    **Deep Explanation:** The Java 21 rule was "do not block inside `synchronized` on a virtual
    thread". Teams encoded that rule in code as `ReentrantLock`. On Java 25 the rule is gone, but the
    encoded workaround remains — and it carries new risk: a lock acquired without `try`/`finally`
    leaks on the exception path, and every later caller blocks forever.

    **Internal Mechanism:** Java 24 reworked `ObjectMonitor` so ownership follows the virtual thread,
    allowing unmount while blocked. `synchronized` is released by the compiler on any exit path,
    which is exactly the guarantee a hand-written lock loses.

    **Common Mistake:** reverting all locks at once without checking the ones that genuinely need
    `tryLock`, fairness or multiple `Condition`s.

    **Production Consideration:** run the change under a virtual-thread load test with a constrained
    carrier pool; measure that a thread blocked in `synchronized` no longer delays unrelated tasks.

    **Follow-up Questions:** Which locks would you keep, and why? How would you detect a leaked lock
    in production?

    See [Migration guide](../migration.md).

    ??? example "Example"
        ```java
        --8<-- "tracks/java25-boot4/modules/01-core-java/src/examples/java/lab/java25boot4/corejava/questions/Q09LockWorkaroundMigrationExample.java"
        ```

### Scoped values or `ThreadLocal` for request-scoped context on virtual threads? { #q10 }

??? question "Reveal answer"

    **Short Answer:** Prefer **scoped values**. They are immutable while bound, have a structural
    lifetime, and cannot leak into an unrelated request when a thread is reused.

    **Deep Explanation:** `ThreadLocal` is mutable, lives until someone calls `remove()`, and on
    pooled or reused carriers a missed `remove()` leaks one request's context into the next.
    `ScopedValue` binds a value for the dynamic extent of a `run`/`call` scope; when the scope exits,
    the binding is gone.

    **Internal Mechanism:** the binding is inherited by child tasks of structured concurrency without
    copying mutable state, and reads outside the scope throw rather than returning stale data.

    **Common Mistake:** reaching for scoped values as a general mutable cache. They cannot be
    written back to by callees.

    **Production Consideration:** keep correlation ids, tenant ids and auth principals in scoped
    values; keep mutable accumulators out.

    **Follow-up Questions:** What breaks if a callee needs to add to the context? How does this
    interact with structured concurrency?

    See [Scoped values](concepts.md#scoped-values).

    ??? example "Example"
        ```java
        --8<-- "tracks/java25-boot4/modules/01-core-java/src/examples/java/lab/java25boot4/corejava/questions/Q10ScopedValuesRequestContextExample.java"
        ```

### How do you make primitive pattern matching safe? { #q11 }

??? question "Reveal answer"

    **Short Answer:** Put the range check **in the pattern** with a `when` guard, and let the
    unmatched case fail loudly instead of truncating.

    **Deep Explanation:** A pattern match proves type, not range. Guarding with
    `when i >= Byte.MIN_VALUE && i <= Byte.MAX_VALUE` makes the language enforce the bound, and a
    fall-through case can throw a domain exception rather than write corrupt data.

    **Internal Mechanism:** guarded patterns are evaluated in declaration order, so the narrowest
    guard must come first; a later unguarded case becomes the explicit "out of range" path.

    **Common Mistake:** guarding only the happy path and letting the remaining case return a
    sentinel like `-1`, which is indistinguishable from a real value.

    **Production Consideration:** prefer throwing at the boundary and mapping to a problem detail
    response, so corrupt values are visible rather than stored.

    **Follow-up Questions:** Why is a sentinel return value dangerous here? Where would you put the
    guard if the value comes from JSON?

    See [Primitive types in patterns](concepts.md#primitive-types-in-patterns).

    ??? example "Example"
        ```java
        --8<-- "tracks/java25-boot4/modules/01-core-java/src/examples/java/lab/java25boot4/corejava/questions/Q11GuardedPrimitivePatternExample.java"
        ```

### Is a hand-written `ReentrantLock` safe if an exception can be thrown while it is held? { #q12 }

??? question "Reveal answer"

    **Short Answer:** Only if the release is in a `finally` block. Without it, the first exception
    leaks the lock and every subsequent caller blocks forever.

    **Deep Explanation:** `synchronized` is released by the compiler on every exit path, including
    exceptions. A manual `lock()`/`unlock()` pair has no such guarantee — the failure mode is not a
    slow request but a permanently stuck subsystem.

    **Internal Mechanism:** the lock remains owned by the thread that took it. Subsequent
    `lock()` calls wait indefinitely; only `tryLock` with a timeout can detect the condition.

    **Common Mistake:** assuming the exception path is rare. In the sequence-generator shape it is
    the *designed* terminal state, so the leak is guaranteed to happen.

    **Production Consideration:** alert on thread dumps showing callers parked on one lock, and
    prefer `synchronized` unless the extra `ReentrantLock` features are genuinely required.

    **Follow-up Questions:** How would you detect this from a thread dump? What does the migration
    guide say about reverting these locks?

    See [Code review: obsolete pinning refactor](code-review.md#obsolete-pinning-refactor).

    ??? example "Example"
        ```java
        --8<-- "tracks/java25-boot4/modules/01-core-java/src/examples/java/lab/java25boot4/corejava/questions/Q12ReentrantLockLeakOnExceptionExample.java"
        ```

### During the Java 25 upgrade you want to replace hand-written batching loops with `windowFixed`. How do you migrate safely? { #q19 }

??? question "Reveal answer"

    **Short Answer:** Treat it as a **behaviour change**, not a refactor. Pin the legacy
    behaviour with characterization tests, including input sizes that are *not* multiples of the
    batch size, before you switch. Then decide whether a difference is a bug fix or a contract
    break.

    **Deep Explanation:** Many legacy loops flush only when a batch is full and silently drop the
    tail. `windowFixed` always emits the final partial window. For the same input the new code
    can therefore write **more** rows. That is the correct fix, but it can surprise a downstream
    system that has quietly been "correct" against the buggy output. Examples include
    reconciliation totals and idempotency keys derived from the batch index.

    **Internal Mechanism:** `windowFixed`'s finisher pushes the remaining buffered elements at
    end of stream. The loop has no equivalent unless someone wrote a post-loop flush.

    **Common Mistake:** testing only sizes that are multiples of the batch size, so old and new
    code look identical. Another mistake is replacing the loop and the downstream consumer in
    the same deploy, so a regression cannot be traced to either one.

    **Production Consideration:** compare row counts between source and sink for one cycle
    after the switch. Alert on any mismatch rather than on errors, because a dropped tail
    produces none.

    **Follow-up Questions:** Is `rowCount(input) == rowCount(output)` a sufficient invariant?
    When is a hand-written loop still the better choice than a gatherer?

    See [Stream gatherers](concepts.md#stream-gatherers) and [Migration guide](../migration.md).

    ??? example "Example"
        ```java
        --8<-- "tracks/java25-boot4/modules/01-core-java/src/examples/java/lab/java25boot4/corejava/questions/Q19BatchingLoopMigrationExample.java"
        ```

<!-- --8<-- [end:senior] -->

<!-- --8<-- [start:scenarios] -->
## Scenario

### After a Java 25 upgrade, one subsystem stops responding under load. Threads are parked on a single lock. What happened? { #q13 }

??? question "Reveal answer"

    **Short Answer:** The upgrade left an obsolete pinning workaround in place. A `ReentrantLock`
    acquired without `finally` leaked on an exception path, and every later caller now blocks
    permanently on that lock.

    **Deep Explanation:** Start from the symptom, not the concept. Latency climbs while CPU stays
    **low** and error rate is flat — the classic signature of threads blocked on a monitor rather
    than a saturated CPU. A thread dump shows many callers parked in `lock()` on the *same* object,
    and exactly one thread that will never release it because it left via an exception.

    **Internal Mechanism:** `ReentrantLock` ownership is manual. If the code path throws between
    `lock()` and `unlock()` — here, the designed "sequence exhausted" terminal state — the lock is
    never released. Java 25 makes this strictly worse than the `synchronized` it replaced, because
    `synchronized` cannot leak.

    **Common Mistake:** assuming the pinning workaround is still needed, and "fixing" it by adding a
    timeout to the caller instead of removing the lock.

    **Production Consideration:** roll forward with `synchronized` (or an atomic counter), add an
    alert on threads parked on one lock, and re-run the virtual-thread load test. Revert any other
    lock that exists only to avoid pinning.

    **Follow-up Questions:** Which metrics separate a lock leak from CPU saturation? Why is
    `tryLock` with a timeout a diagnostic, not a fix?

    See [Production](production.md) and [Code review: obsolete pinning refactor](code-review.md#obsolete-pinning-refactor).

    ??? example "Example"
        ```java
        --8<-- "tracks/java25-boot4/modules/01-core-java/src/examples/java/lab/java25boot4/corejava/questions/Q13PinningWorkaroundDeadlockScenarioExample.java"
        ```

### After the export job was refactored to use stream gatherers, reconciliation reports a few rows missing on some nights but not others. No errors are logged and all tests pass. What happened? { #q20 }

??? question "Reveal answer"

    **Short Answer:** The refactored custom gatherer has **no finisher**. When the row count is
    not a multiple of the batch size, the last partial batch stays in the gatherer's state and
    is never pushed downstream. The test fixture used an exact multiple, so tests never showed
    the problem.

    **Deep Explanation:** Start from the pattern in the symptom. The loss is small, always fewer
    rows than one batch, and it depends on the day's row count rather than on load or failures.
    That rules out timeouts and exceptions, and points to *end-of-input handling*. Compare
    `count(source) - count(sink)` against `count(source) % batchSize`. If they always match,
    the tail is being dropped.

    **Internal Mechanism:** the integrator pushes only when a batch is full. Without a finisher,
    nothing runs after the last element. The leftover rows are discarded with the gatherer state
    when the stream completes, so no exception is thrown and the stream completes normally.

    **Common Mistake:** adding retries or raising timeouts because "rows went missing". Another
    mistake is "fixing" it by choosing a batch size that divides the current data volume.

    **Production Consideration:** replace the custom gatherer with `Gatherers.windowFixed`, or
    add the finisher. Add a test with a non-multiple input size. Keep a source-vs-sink count
    check as a monitored invariant.

    **Follow-up Questions:** Why does a modulo check confirm the hypothesis so quickly? Which
    other custom gatherers in the codebase need the same test?

    See [How a gatherer plugs into a stream](concepts.md#how-a-gatherer-plugs-into-a-stream)
    and [Custom gatherer and its finisher](#q16).

    ??? example "Example"
        ```java
        --8<-- "tracks/java25-boot4/modules/01-core-java/src/examples/java/lab/java25boot4/corejava/questions/Q20MissingRowsScenarioExample.java"
        ```

<!-- --8<-- [end:scenarios] -->

## Related

- [Concepts](concepts.md)
- [Code review](code-review.md)
- [Solutions](solutions.md)
- [Baseline Core Java questions](../../../topics/core-java/questions.md)

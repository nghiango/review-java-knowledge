# Core Java Interview Questions

<!-- --8<-- [start:basic] -->
## Basic
### What is the difference between an `interface` and an `abstract class` in Java? When would you choose one over the other?

??? question "Reveal answer"

    **Short Answer:**
    
    An abstract class represents a shared base type and is appropriate when related classes share state, constructor logic, or common implementation. It can contain instance fields, constructors, abstract methods, concrete methods, and final methods. However, a class can extend only one abstract class.

    An interface primarily defines a contract or capability. It cannot hold mutable instance state, although it can contain constants and default, static, and private methods. A class can implement multiple interfaces.

    I generally choose an interface for API boundaries, dependency inversion, interchangeable implementations, and capabilities that can apply to otherwise unrelated classes.

    I choose an abstract class when closely related classes need shared state, protected helper methods, construction rules, or a common algorithm whose certain steps can be customized by subclasses.

    ??? example "Example"

        ```java
        --8<-- "modules/01-core-java/src/examples/java/lab/corejava/questions/InterfaceVsAbstractClassExample.java"
        ```

### What is the difference between method overloading and method overriding?

??? question "Reveal answer"

    Overloading means defining methods with the same name but different parameter lists. It is resolved at compile time and is useful when the same conceptual operation accepts different inputs. The return type alone cannot distinguish overloaded methods.

    Overriding means that a subclass provides a specialized implementation of an inherited instance method. It is resolved at runtime based on the concrete object. The overriding method cannot reduce visibility, return an incompatible type, or declare broader checked exceptions.

    ??? example "Example"

        ```java
            void send(String message) {}

            void send(String message, String recipient) {}

            void send(byte[] data) {}

            // Overriding
            class Animal {
                public void speak() {
                    System.out.println("Animal sound");
                }
            }

            class Dog extends Animal {
                @Override
                public void speak() {
                    System.out.println("Woof");
                }
            }
        ```

### What is the difference between `==` and `equals`?

??? question "Reveal answer"

    **Short Answer:** For primitives, `==` compares values; for references it compares identity.
    `equals` compares logical equality when the type overrides it. [Concept](/topics/core-java/concepts.md#equality-hashing-and-ordering)

    ??? example "Example"

        ```java
        --8<-- "modules/01-core-java/src/examples/java/lab/corejava/questions/Q01EqualsVsIdentityExample.java"
        ```

### What contract connects `equals` and `hashCode`?

??? question "Reveal answer"

    **Short Answer:** 
    
    A HashMap first uses the key's `hashCode()` to determine the bucket. It then uses `equals()` to compare the key with entries in that bucket. If two objects are equal, they must return the same hash code. However, two objects with the same hash code do not equal because collisions are possible.

    If I override `equals()` without overriding `hashCode()`, logically equal objects may be placed in different buckets. This can cause failed lookups or duplicate logical values in a `HashSet`. [Concept](/topics/core-java/concepts.md#equality-hashing-and-ordering)

    ??? example "Example"

        ```java
        --8<-- "modules/01-core-java/src/examples/java/lab/corejava/questions/Q02EqualsHashCodeContractExample.java"
        ```

### What problem do records solve?

??? question "Reveal answer"

    **Short Answer:** Records concisely declare transparent value carriers with final components and
    component-based equality. They are shallowly, not deeply, immutable. [Concept](/topics/core-java/concepts.md#immutability-and-java-21-data-types)

    ??? example "Example"

        ```java
        --8<-- "modules/01-core-java/src/examples/java/lab/corejava/questions/Q03RecordImmutabilityExample.java"
        ```

### Checked versus unchecked exceptions?

??? question "Reveal answer"

    **Short Answer:** Checked exceptions are enforced by the compiler; unchecked exceptions are not.
    Choose based on whether callers can meaningfully recover, not by habit. [Concept](/topics/core-java/concepts.md#exceptions-and-resources)

    ??? example "Example"

        ```java
        --8<-- "modules/01-core-java/src/examples/java/lab/corejava/questions/Q04CheckedVsUncheckedExample.java"
        ```

### What is Optional for?

??? question "Reveal answer"

    **Short Answer:** Primarily to make expected absence explicit in a return type. It is not a universal
    replacement for every nullable field or parameter. [Concept](/topics/core-java/concepts.md#optional)

    ??? example "Example"

        ```java
        --8<-- "modules/01-core-java/src/examples/java/lab/corejava/questions/Q05OptionalUsageExample.java"
        ```

### List, Set or Map?

??? question "Reveal answer"

    **Short Answer:** List models position and duplicates, Set uniqueness, and Map key-to-value
    association. Select by required semantics before implementation performance. [Concept](/topics/core-java/concepts.md#collections)

    ??? example "Example"

        ```java
        --8<-- "modules/01-core-java/src/examples/java/lab/corejava/questions/Q06CollectionsHierarchyExample.java"
        ```

### Intermediate versus terminal stream operation?

??? question "Reveal answer"

    **Short Answer:** Intermediate operations build a lazy pipeline; a terminal operation drives
    traversal and produces a result or side effect. [Concept](/topics/core-java/concepts.md#streams)

    ??? example "Example"

        ```java
        --8<-- "modules/01-core-java/src/examples/java/lab/corejava/questions/Q08StreamLazinessExample.java"
        ```

### What do `? extends T` and `? super T` mean?

??? question "Reveal answer"

    **Short Answer:** `extends` safely reads values as T from a producer; `super` safely writes T into a
    consumer—PECS. [Concept](/topics/core-java/concepts.md#generics-and-pecs)

    ??? example "Example"

        ```java
        --8<-- "modules/01-core-java/src/examples/java/lab/corejava/questions/Q07GenericsPecsExample.java"
        ```

<!-- --8<-- [end:basic] -->

<!-- --8<-- [start:intermediate] -->
## Intermediate

### How does HashMap find a key?

??? question "Reveal answer"

    **Short Answer:** It spreads `hashCode`, masks to a bucket, then checks hash and equality.

    **Internal Mechanism:** Buckets hold nodes as lists or trees; resize changes the mask and redistributes nodes.

    **Common Mistake:** Assuming hash equality means object equality. [Internals](/topics/core-java/concepts.md#hashmap-lookup)

    ??? example "Example"

        ```java
        --8<-- "modules/01-core-java/src/examples/java/lab/corejava/questions/Q09HashMapInternalsExample.java"
        ```

### When does a collision chain treeify?

??? question "Reveal answer"

    **Short Answer:** Around eight nodes, but only when the table is at least 64 entries.

    **Internal Mechanism:** Below the minimum capacity HashMap prefers resize; trees can untreeify as they shrink.

    **Common Mistake:** Treating implementation constants as API guarantees. [Internals](/topics/core-java/concepts.md#hashmap-lookup)

    ??? example "Example"

        ```java
        --8<-- "modules/01-core-java/src/examples/java/lab/corejava/questions/Q10ArrayListVsLinkedListExample.java"
        ```

### Why is a mutable HashMap key dangerous?

??? question "Reveal answer"

    **Short Answer:** Mutation can change its lookup bucket while the node remains in the insertion bucket.

    **Internal Mechanism:** HashMap never watches or re-indexes key state.

    **Common Mistake:** Replacing HashMap with ConcurrentHashMap; concurrency does not stabilize identity.
    [Review](/topics/core-java/code-review.md#mutable-map-key) · [Solution](/topics/core-java/solutions.md#immutable-map-identity)

    ??? example "Example"

        ```java
        --8<-- "modules/01-core-java/src/examples/java/lab/corejava/questions/Q11ComparableVsComparatorExample.java"
        ```

### What happens when ArrayList grows or inserts in the middle?

??? question "Reveal answer"

    **Short Answer:** Append is amortized O(1); growth copies O(n), and middle insertion shifts a suffix.

    **Internal Mechanism:** Elements are references in a contiguous array.

    **Common Mistake:** Choosing LinkedList for indexed or cache-sensitive workloads without measuring.
    [Internals](/topics/core-java/concepts.md#arraylist-growth-and-iteration)

    ??? example "Example"

        ```java
        --8<-- "modules/01-core-java/src/examples/java/lab/corejava/questions/Q12ShallowVsDeepImmutabilityExample.java"
        ```

### Why should Comparator usually agree with equals?

??? question "Reveal answer"

    **Short Answer:** Sorted sets/maps treat `compare(a,b)==0` as the same key even if `equals` disagrees.

    **Internal Mechanism:** Tree navigation and uniqueness use comparison, not hashing.

    **Common Mistake:** Comparing only a non-unique display field. [Concept](/topics/core-java/concepts.md#equality-hashing-and-ordering)

    ??? example "Example"

        ```java
        --8<-- "modules/01-core-java/src/examples/java/lab/corejava/questions/Q13ConcurrentHashMapExample.java"
        ```

### What does type erasure remove?

??? question "Reveal answer"

    **Short Answer:** Most runtime type arguments are replaced by bounds; casts and bridge methods preserve source semantics.

    **Internal Mechanism:** Generic signatures may remain as metadata, but objects are not generally reified.

    **Common Mistake:** Expecting `instanceof List<String>` or `new T()`. [Internals](/topics/core-java/concepts.md#type-erasure)

    ??? example "Example"

        ```java
        --8<-- "modules/01-core-java/src/examples/java/lab/corejava/questions/Q14TypeErasureExample.java"
        ```

### How do lazy and stateful stream operations differ?

??? question "Reveal answer"

    **Short Answer:** Laziness delays traversal; stateful operations such as `sorted` may buffer before emitting.

    **Internal Mechanism:** The terminal operation drives a sink chain; stateful stages form barriers.

    **Common Mistake:** Assuming each stage first creates a full collection. [Internals](/topics/core-java/concepts.md#stream-execution)

    ??? example "Example"

        ```java
        --8<-- "modules/01-core-java/src/examples/java/lab/corejava/questions/Q15StatefulStreamOperationsExample.java"
        ```

### What happens if both the body and `close()` throw?

??? question "Reveal answer"

    **Short Answer:** The body exception remains primary and close failures are suppressed.

    **Internal Mechanism:** Compiler-generated nested close logic calls `addSuppressed` in reverse resource order.

    **Common Mistake:** Manual finally blocks that replace the original failure. [Internals](/topics/core-java/concepts.md#try-with-resources-translation)

    ??? example "Example"

        ```java
        --8<-- "modules/01-core-java/src/examples/java/lab/corejava/questions/Q16SuppressedExceptionsExample.java"
        ```

### How do pattern matching for switch and record patterns enhance type safety and exhaustiveness?

??? question "Reveal answer"

    **Short Answer:** Pattern matching for switch eliminates unsafe explicit casting and enables compile-time exhaustiveness checking over sealed hierarchies, while record patterns deconstruct components directly with optional `when` guards.

    **Internal Mechanism:** The compiler verifies exhaustiveness over sealed type hierarchies without requiring an unnecessary `default` clause, and translates pattern matching via `invokedynamic` calling `TypeSwitch` bootstrap methods.

    **Common Mistake:** Adding an explicit `default` branch to a sealed switch statement, which silently disables compiler warnings when a new permitted subtype is added to the hierarchy. [Concepts](/topics/core-java/concepts.md#immutability-and-java-21-data-types)

    ??? example "Example"

        ```java
        --8<-- "modules/01-core-java/src/examples/java/lab/corejava/questions/Q24PatternMatchingSwitchExample.java"
        ```

### What contract do Sequenced Collections introduce and how do their reverse-order views work?

??? question "Reveal answer"

    **Short Answer:** Sequenced collections (`SequencedCollection`, `SequencedSet`, `SequencedMap`) provide a uniform contract for collections with defined encounter order (`getFirst()`, `getLast()`, `addFirst()`, `addLast()`) and lightweight `reversed()` views.

    **Internal Mechanism:** The `reversed()` method returns an un-copied reverse-ordered view backed directly by the original collection; mutations through either view reflect immediately in the other.

    **Common Mistake:** Manually creating reversed copies of lists or deques using iteration or `Collections.reverse()`, which incurs $O(N)$ allocation and breaks synchronization with the underlying source. [Concepts](/topics/core-java/concepts.md#collections)

    ??? example "Example"

        ```java
        --8<-- "modules/01-core-java/src/examples/java/lab/corejava/questions/Q25SequencedCollectionsExample.java"
        ```

<!-- --8<-- [end:intermediate] -->

<!-- --8<-- [start:senior] -->
## Senior

### A cache intermittently misses keys that appear during iteration. Diagnose it.

??? question "Reveal answer"

    **Short Answer:** Check whether equality/hash fields mutate after insertion or disagree.

    **Deep Explanation:** The node remains in its insertion bucket while lookup computes a new bucket.

    **Internal Mechanism:** Hash spread and bucket masking precede `equals` checks.

    **Example:** [Mutable-key review](/topics/core-java/code-review.md#mutable-map-key).

    **Common Mistake:** Adding synchronization or switching to ConcurrentHashMap.

    **Production Consideration:** Use a final immutable identity type; migrate changed identity explicitly.

    **Follow-up Questions:** How would you detect orphaned entries? What equality policy fits JPA entities?

    ??? example "Example"

        ```java
        --8<-- "modules/01-core-java/src/examples/java/lab/corejava/questions/Q17MutableKeyFailureExample.java"
        ```

### Changing equality breaks deduplication after a release. How do you review it?

??? question "Reveal answer"

    **Short Answer:** Treat equality/order semantics as a persisted API contract and compare old/new fields.

    **Deep Explanation:** Sets, maps, caches and serialized dedup keys may all depend on the old identity domain.

    **Internal Mechanism:** Hash structures use both hash and equality; sorted structures use comparison equality.

    **Example:** [Equality solution](/topics/core-java/solutions.md#immutable-map-identity).

    **Common Mistake:** Updating `equals` without `hashCode`, Comparator, migrations or compatibility tests.

    **Production Consideration:** Version external keys and rehearse cache/data migration.

    **Follow-up Questions:** Can generated database IDs define equality before persistence?

    ??? example "Example"

        ```java
        --8<-- "modules/01-core-java/src/examples/java/lab/corejava/questions/Q18EqualityContractEvolutionExample.java"
        ```

### A parallel stream calls a pricing API and throughput collapses. Redesign it.

??? question "Reveal answer"

    **Short Answer:** Remove blocking I/O from the common pool; use sequential work or an explicit bounded executor.

    **Deep Explanation:** More tasks do not create remote capacity; parked workers starve unrelated common-pool work.

    **Internal Mechanism:** Parallel streams split work into ForkJoin tasks and merge results.

    **Example:** [Stream review](/topics/core-java/code-review.md#stream-and-parallel-side-effects).

    **Common Mistake:** Raising common-pool parallelism globally.

    **Production Consideration:** Bound concurrency to downstream limits and retain input identity in failures.

    **Follow-up Questions:** When would virtual threads be preferable? How do you preserve order?

    ??? example "Example"

        ```java
        --8<-- "modules/01-core-java/src/examples/java/lab/corejava/questions/Q19ParallelStreamStarvationExample.java"
        ```

### Optional appears in DTOs, entity fields and method parameters. What is wrong?

??? question "Reveal answer"

    **Short Answer:** It creates ambiguous double-absence and framework friction without clarifying return absence.

    **Deep Explanation:** Required inputs should be validated; nullable transport fields need explicit schema semantics.

    **Internal Mechanism:** Optional is an ordinary value-based container, not language-level null safety.

    **Example:** [Optional review](/topics/core-java/code-review.md#optional-and-exception-misuse).

    **Common Mistake:** Replacing every null mechanically with Optional.

    **Production Consideration:** Define absence separately at domain, persistence and transport boundaries.

    **Follow-up Questions:** When is Optional as a parameter defensible?

    ??? example "Example"

        ```java
        --8<-- "modules/01-core-java/src/examples/java/lab/corejava/questions/Q20OptionalMisuseExample.java"
        ```

### A CSV import leaks descriptors and leaves half the rows applied. Redesign it.

??? question "Reveal answer"

    **Short Answer:** Make resource ownership explicit, parse into an immutable result, then commit under an explicit policy.

    **Deep Explanation:** Closing and atomicity are separate concerns; try-with-resources fixes lifecycle, not partial writes.

    **Internal Mechanism:** Close failures become suppressed exceptions; caller-list mutation has no rollback.

    **Example:** [Resource review](/topics/core-java/code-review.md#resource-and-collection-mutation).

    **Common Mistake:** Adding only `finally { close(); }` and ignoring partial state.

    **Production Consideration:** Large imports may require transactional chunks, idempotency and checkpoints.

    **Follow-up Questions:** Who owns a Reader passed as an argument? How are rejected rows reported?

    ??? example "Example"

        ```java
        --8<-- "modules/01-core-java/src/examples/java/lab/corejava/questions/Q21ResourceSafetyAndAtomicityExample.java"
        ```

### Legacy Java native serialization introduces remote code execution and invariant bypass risks. How do you safely eliminate it?

??? question "Reveal answer"

    **Short Answer:** Standard `java.io.Serializable` bypasses class constructors during deserialization, creating security vulnerabilities and invariant violations. Migrate to records or explicit formats (JSON, Protobuf).

    **Deep Explanation:** When an object is deserialized via `ObjectInputStream`, the JVM instantiates it using bytecode reflection without calling its constructor or validation logic. Malicious byte streams can instantiate corrupt domain states or trigger gadget chains leading to arbitrary code execution.

    **Internal Mechanism:** Records deserialize through their canonical constructor, guaranteeing that constructor preconditions, range checks, and defensive copies cannot be bypassed during deserialization.

    **Example:** [Record immutability](/topics/core-java/concepts.md#immutability-and-java-21-data-types).

    **Common Mistake:** Relying on `readObject()` to patch up broken invariants after unconstrained field assignment has already occurred.

    **Production Consideration:** Configure JVM serialization filters (`jdk.serialFilter`) to reject unvetted class names if legacy RMI or serialization must temporarily remain.

    **Follow-up Questions:**
    - How does class loading and bytecode verification interact with deserialization gadgets? See [JVM: Class Loading Lifecycle](/topics/jvm/questions.md#what-are-the-phases-of-the-class-loading-and-linking-lifecycle)
    - How does Spring Security protect against serialization vulnerabilities in session tokens? See [Spring Security: Session Management](/topics/spring-security/questions.md)

    ??? example "Example"

        ```java
        --8<-- "modules/01-core-java/src/examples/java/lab/corejava/questions/Q26SerializationSafetyExample.java"
        ```

### A plugin system encounters ClassCastException and Metaspace leaks during dynamic reloading. Diagnose and redesign it.

??? question "Reveal answer"

    **Short Answer:** Class identity is defined by the pair `(FullyQualifiedName, DefiningClassLoader)`. Retaining references to loaded classes or their ClassLoader prevents Metaspace garbage collection and causes ClassCastException upon cast.

    **Deep Explanation:** A class is only eligible for unloading when its defining `ClassLoader` is unreachable. Static fields, `ThreadLocal`s, or callbacks registered into parent application loaders prevent the child loader from being collected, pinning its entire Metaspace allocation.

    **Internal Mechanism:** The JVM enforces that types loaded by separate `ClassLoader` instances are completely disjoint in the type system, even if compiled from byte-for-byte identical source code.

    **Example:** [ClassLoader isolation](/topics/core-java/concepts.md).

    **Common Mistake:** Closing a `URLClassLoader` without dereferencing all instances, threads, and thread-local variables created by that loader.

    **Production Consideration:** Isolate plugin communication through shared interfaces loaded strictly by the parent/bootstrap ClassLoader, and mandate explicit lifecycle teardown.

    **Follow-up Questions:**
    - What JVM flags track Metaspace memory allocations and class unloading events? See [JVM: Metaspace Internals](/topics/jvm/questions.md#what-is-metaspace-and-how-does-it-differ-from-permgen)
    - How does Spring Framework manage bean definitions dynamically across application contexts? See [Spring Core: IoC Container](/topics/spring-core/questions.md#what-is-inversion-of-control-ioc-and-how-does-dependency-injection-di-relate-to-it)

    ??? example "Example"

        ```java
        --8<-- "modules/01-core-java/src/examples/java/lab/corejava/questions/Q27ClassLoaderIsolationExample.java"
        ```

### High-frequency counter updates on multi-socket servers cause heavy CPU pipeline stalls. Diagnose and redesign it.

??? question "Reveal answer"

    **Short Answer:** Atomic variables (`AtomicLong`) or shared volatile fields suffer from CPU cache-line bouncing (false sharing) under heavy multi-threaded write contention; redesign using striped cell accumulators (`LongAdder`).

    **Deep Explanation:** Multi-core processors fetch memory in 64-byte cache lines. When multiple CPU cores repeatedly modify variables on the same or adjacent addresses, hardware cache coherency protocols (MESI) invalidate the entire cache line across all cores, saturating the interconnect bus.

    **Internal Mechanism:** `LongAdder` dynamically scales an internal array of padded `Cell`s (annotated with `@Contended`) based on thread contention, so each worker thread writes to an independent cache line.

    **Example:** [Concurrent data structures](/topics/core-java/concepts.md).

    **Common Mistake:** Using `AtomicLong.incrementAndGet()` in hot loops and assuming CAS hardware instructions scale linearly with CPU core counts.

    **Production Consideration:** Use `LongAdder` or `LongAccumulator` when throughput matters more than reading an instantaneous point-in-time exact sum; use `AtomicLong` only when strict monotonic sequencing is required.

    **Follow-up Questions:**
    - How does the Java Memory Model guarantee visibility of cell updates upon summation? See [Concurrency: Safe Publication](/topics/concurrency/questions.md#what-constitutes-safe-publication-of-shared-objects-in-the-java-memory-model)
    - How are hardware cache misses and IPC (instructions per cycle) diagnosed using profilers? See [Performance: Hardware Counters and Profiling](/topics/performance/questions.md)

    ??? example "Example"

        ```java
        --8<-- "modules/01-core-java/src/examples/java/lab/corejava/questions/Q28FalseSharingPaddingExample.java"
        ```

<!-- --8<-- [end:senior] -->

<!-- --8<-- [start:scenarios] -->
## Scenarios

### The process fails to open files after several hours

??? question "Reveal answer"

    **Short Answer:** Measure descriptors and correlate growth with import success/failure paths.

    **Deep Explanation:** Normal heap and CPU do not rule out exhaustion of an OS resource.

    **Internal Mechanism:** Unclosed readers retain file descriptors until deterministic close or eventual cleanup.

    **Example:** [Resource review](/topics/core-java/code-review.md#resource-and-collection-mutation).

    **Common Mistake:** Increasing the descriptor limit before fixing ownership.

    **Production Consideration:** Monitor open descriptors and test closure during read and close failures.

    **Follow-up Questions:** How are suppressed exceptions inspected?

    ??? example "Example"

        ```java
        --8<-- "modules/01-core-java/src/examples/java/lab/corejava/questions/Q22DescriptorExhaustionScenarioExample.java"
        ```

### Reports contain missing and reordered rows while CPU is low

??? question "Reveal answer"

    **Short Answer:** Inspect shared accumulators, blocking common-pool workers and the ordering contract.

    **Deep Explanation:** Low CPU can mean workers are parked on I/O while unsafe mutation loses results.

    **Internal Mechanism:** Parallel `forEach` does not serialize list appends or preserve side-effect order.

    **Example:** [Stream review](/topics/core-java/code-review.md#stream-and-parallel-side-effects).

    **Common Mistake:** Assuming parallel always increases throughput.

    **Production Consideration:** Use an explicit executor, downstream concurrency budget and cardinality/order metrics.

    **Follow-up Questions:** What changes if output may be unordered?

    ??? example "Example"

        ```java
        --8<-- "modules/01-core-java/src/examples/java/lab/corejava/questions/Q23StreamConcurrencyBugScenarioExample.java"
        ```

### Container killed by OS OOM-Killer despite low heap occupancy during high-throughput I/O

??? question "Reveal answer"

    **Short Answer:** Inspect off-heap native allocations (`DirectByteBuffer` or Netty byte buffers); off-heap allocations bypass JVM heap limits and trigger host cgroup memory kill (Exit 137).

    **Deep Explanation:** `ByteBuffer.allocateDirect()` allocates native memory via C `malloc`. The JVM tracks this via a lightweight heap reference associated with a `Cleaner` (PhantomReference). If heap pressure remains too low to trigger GC, old direct buffers are never unmapped, leading to silent native exhaustion.

    **Internal Mechanism:** Direct buffers only deallocate native memory when their corresponding Java phantom reference is cleared and enqueued during a garbage collection cycle.

    **Example:** [Direct memory leak scenario](/topics/core-java/code-review.md).

    **Common Mistake:** Tuning `-Xmx` higher, which actually worsens the problem because higher heap limits delay garbage collection of direct buffer phantom references.

    **Production Consideration:** Limit direct memory with `-XX:MaxDirectMemorySize` to force a synchronous JVM `OutOfMemoryError` before the Linux OOMKiller destroys the container, and use pooled direct buffers with deterministic release (`try-finally`).

    **Follow-up Questions:**
    - How does Netty manage reference-counted off-heap byte buffers in reactive applications? See [WebClient / WebFlux: Buffer Management](/topics/webclient-webflux/questions.md)
    - How do Native Memory Tracking (NMT) and jemalloc profiling isolate off-heap leaks? See [JVM: Memory Architecture and NMT](/topics/jvm/questions.md#how-is-jvm-memory-divided-between-stack-and-heap)

    ??? example "Example"

        ```java
        --8<-- "modules/01-core-java/src/examples/java/lab/corejava/questions/Q29DirectMemoryLeakScenarioExample.java"
        ```

### A scheduled background job stops executing without any error logged

??? question "Reveal answer"

    **Short Answer:** An unhandled `RuntimeException` or `Error` escaped from the runnable task passed to `ScheduledExecutorService`, permanently cancelling all future periodic executions.

    **Deep Explanation:** According to the `ScheduledExecutorService.scheduleAtFixedRate` contract, if any execution of the task encounters an unhandled exception, subsequent executions are suppressed and the returned `ScheduledFuture` transitions to cancelled/done.

    **Internal Mechanism:** The worker thread catches the uncaught exception, stores it in the `FutureTask` outcome state, and ceases re-queuing the task for future scheduled periods.

    **Example:** [Scheduled executor error suppression](/topics/core-java/code-review.md).

    **Common Mistake:** Assuming unhandled exceptions are logged to stdout/stderr or routed to `Thread.UncaughtExceptionHandler`.

    **Production Consideration:** Always wrap the entire body of scheduled runnable tasks in a top-level `try-catch (Throwable t)` block that logs failures and increments an error metric.

    **Follow-up Questions:**
    - How do Spring's `@Scheduled` and `TaskScheduler` handle uncaught exceptions? See [Spring Boot: Scheduling Internals](/topics/spring-boot/questions.md)
    - What thread pool sizing and rejection policies prevent executor queue starvation? See [Concurrency: ThreadPoolExecutor Configuration](/topics/concurrency/questions.md#what-are-the-core-parameters-of-threadpoolexecutor-and-how-do-its-4-rejection-policies-work)

    ??? example "Example"

        ```java
        --8<-- "modules/01-core-java/src/examples/java/lab/corejava/questions/Q30ScheduledExecutorFailureScenarioExample.java"
        ```

<!-- --8<-- [end:scenarios] -->

## Practice Q&A

Quick-recall questions. Answers are collapsed; think before revealing. The canonical
versions of these questions, with runnable example classes, live in the sections above.

### Why is composition often preferred over inheritance?

??? question "Reveal answer"
    Inheritance models an "is-a" relationship, while composition models a "has-a" or "uses-a" relationship.

    Composition is often preferred because it produces looser coupling. An object delegates behavior to another component, which can be replaced without changin the object's class hierachy. This improves flexibility, maintainability, and testability.

    Inheritance can create rigid and fragile hierarchies. A change in a parent class may unexpected affect its subclasses, and an inappropriate subclass may violate the Liskov Substitution Principle. Therefore, I use inheritance only when there is a genuine and stable "is-a" relationship.


    ??? example "Example"

        ```java
            // Bad example: Inheritance
            class EmailNotificationService extends SmtpEmailSender {
                public void notifyUser(String message) {
                    sendEmail(message);
                }
            }

            // Good example: Composition
            class NotificationService {
                private final MessageSender sender;
                
                public NotificationService(MessageSender sender) {
                    this.sender = sender;
                }
                
                public void notifyUser(String message) {
                    sender.send(message);
                }
            }

            var emailService =
                    new NotificationService(new EmailSender());

            var smsService =
                    new NotificationService(new SmsSender());
        ```

### How do the four OOP pillars protect business invariants?

??? question "Reveal answer"
    - **Encapsulate valid state and expose behavior through stable contracts.**
    - **Mechanism:** constructors and domain operations enforce invariants; interfaces separate callers from implementation. Dynamic dispatch selects overridden instance behavior.
    - **Failure:** public setters permit invalid intermediate states; inheritance can expose parent assumptions.
    - **Fix:** validate value objects, keep mutation behind domain methods, and prefer composition for variable behavior.
    - **Production:** test invalid transitions, not getter coverage. Avoid splitting one invariant across services without a consistency protocol.
    - **Follow-up:** Which rules belong in database constraints as well as domain code?
    - **Takeaway:** Encapsulation protects rules, not merely fields.

### When is composition safer than inheritance?

??? question "Reveal answer"
    - **Prefer delegation unless a stable subtype genuinely satisfies its parent's contract.**
    - **Mechanism:** subclasses inherit implementation assumptions; decorators depend on a narrower interface and can combine behaviors.
    - **Failure:** an overridden method changes behavior relied upon by another parent method. Test substitutability, including exceptions and preconditions.
    - **Fix:** inject collaborators; keep framework inheritance narrow and intentional. A filter base class can be appropriate without making the whole domain hierarchical.
    - **Trade-off:** composition adds forwarding and wiring; inheritance can express a deliberately designed template method succinctly.
    - **Follow-up:** Would a parent upgrade break subclasses without a compilation error?
    - **Takeaway:** Reuse behavior without inheriting accidental obligations.

### Interface, abstract class, or sealed hierarchy: how do you choose?

??? question "Reveal answer"
    - **Use interfaces for open contracts, abstract classes for shared implementation, sealed types for closed alternatives.**
    - **Mechanism:** interfaces permit multiple implemented capabilities; abstract classes supply instance state and constructors but consume the single superclass slot.
    - **Failure:** adding abstract interface methods breaks implementers; broad default methods can hide incompatible semantics.
    - **Fix:** evolve contracts deliberately. Use sealed results when the owner controls all variants and exhaustive handling matters.
    - **Trade-off:** sealing improves exhaustiveness but restricts third-party extension and requires coordinated evolution.
    - **Follow-up:** How do independently deployed binaries behave when a new subtype appears?
    - **Takeaway:** Choose openness explicitly, not by habit.

### What makes a functional interface, and when are primitive specializations useful?

??? question "Reveal answer"
    - **A functional interface has one abstract method after inheritance and override rules are applied.**
    - **Mechanism:** lambdas and method references target that contract. `Predicate`, `Function`, `Consumer`, and `Supplier` model tests, transformations, effects, and deferred values.
    - **Failure:** boxing in hot pipelines adds allocation; a captured mutable object remains mutable despite an effectively-final reference.
    - **Fix:** use `IntPredicate` or `ToLongFunction` where profiling supports it; make captured state immutable or synchronized.
    - **Trade-off:** domain-specific interfaces explain meaning better than deeply nested generic functions, but add types.
    - **Follow-up:** Why does capturing `this` retain the enclosing object?
    - **Takeaway:** A function contract says nothing by itself about purity or thread safety.

### When does a stream execute, and when is a loop the better choice?

??? question "Reveal answer"
    - **Streams execute lazily at terminal operations; choose loops for explicit control and complex effects.**
    - **Mechanism:** stateless stages can fuse; stateful operations such as sorting buffer data. Short-circuiting can avoid processing the entire input.
    - **Failure:** side effects may be skipped by optimizations, reordered in parallel execution, or partially applied before failure.
    - **Fix:** keep transformations pure, close resource-backed streams, and use loops for retries or transactional workflows.
    - **Production:** measure allocation and blocking with JFR; parallel streams are not a default server-side I/O executor.
    - **Comparison:** choose according to the actual operation, not a team-wide preference.

        | Dimension | Traditional for-loop | Sequential Stream API |
        |---|---|---|
        | Intent | Explicit algorithm and local control | Declarative filter/map/reduce pipeline |
        | Early termination | `break`, `continue`, multiple exits | `findFirst`, `anyMatch`, `limit`, `takeWhile`; no arbitrary `break` |
        | Exceptions | Checked exceptions and per-item recovery are direct | Standard function interfaces need handling/adaptation |
        | State | Mutable local accumulator is visible and owned | Prefer stateless functions and collector-owned state |
        | Execution | Runs immediately as control reaches it | Lazy until a terminal operation; stages may be elided |
        | Allocation | Can minimize intermediates and pre-size output | Pipeline/boxing overhead may exist; primitive streams and JIT can reduce it |
        | Debugging | Convenient for branching and step-by-step inspection | Clear for simple transformations; long chains can obscure failures |
        | Performance | Often good for tiny inputs or complex branches | Can be competitive; neither wins universally |

    - **Follow-up:** Why might `peek` not run before `count`? What changes if `sorted` precedes `limit`?
    - **Takeaway:** Use streams to describe transformations, not to disguise workflows.

### What do `final`, `volatile`, `synchronized`, `transient`, `native`, and `static` actually guarantee?

Also relevant: [Concurrency](../concurrency/index.md)

??? question "Reveal answer"
    - **These keywords govern different contracts; none means general-purpose thread safety.**
    - **Mechanism:** `final` prevents reassignment; `volatile` establishes visibility/order; `synchronized` adds mutual exclusion. `static` is class-associated state, per defining class loader.
    - **Failure:** `final List` can mutate; `volatile count++` races; static maps retain objects. Final-field initialization safety requires correct construction without `this` escape.
    - **Fix:** protect compound invariants with locks or atomic state, and publish references through a defined concurrency boundary.
    - **Nuance:** `transient` affects default Java serialization, not all JSON mapping. `native` declares a native implementation; FFM does not require that modifier.
    - **Follow-up:** Is an immutable object's publication equivalent to a volatile write?
    - **Takeaway:** Identify the exact guarantee before choosing the keyword.

### Why does `ArrayList` usually outperform `LinkedList`?

??? question "Reveal answer"
    - **Contiguous storage and low allocation usually beat pointer-based insertion advantages.**
    - **Mechanism:** array lookup is constant time; append is amortized constant time; middle edits shift elements. Linked-list indexing traverses nodes.
    - **Failure:** claiming constant-time linked-list insertion ignores finding the position. Node allocation and pointer chasing increase GC and cache misses.
    - **Fix:** default to `ArrayList`; use `ArrayDeque` for queues and stacks. Pre-size when bounds are known without overallocating enormous buffers.
    - **Production:** benchmark realistic iteration/edit patterns and retained memory; growth factors and object sizes are implementation details.
    - **Follow-up:** Does retaining a positioned list iterator change the trade-off?
    - **Takeaway:** Include locality and allocation in complexity reasoning.

### How do hashing, equality, collision handling, and resizing affect `HashMap` correctness?

Canonical: [Equality contract](#what-contract-connects-equals-and-hashcode)

??? question "Reveal answer"
    - **Stable, compatible `equals` and `hashCode` are prerequisites for reliable lookup.**
    - **Mechanism:** a spread hash selects a power-of-two bucket; equality resolves collisions. OpenJDK treeifies crowded bins when capacity permits; resize redistributes entries.
    - **Failure:** mutated key state leaves entries in old buckets. Equal objects with different hashes may never be compared. Records are only shallowly immutable.
    - **Fix:** use stable value keys, defensive copies, and contract tests for equality, hashing, and mutation. Never use concurrent writes to a plain `HashMap`.
    - **Trade-off:** tree bins mitigate collisions but are not a universal logarithmic guarantee for every adversarial, non-comparable key workload; thresholds are implementation details.
    - **Follow-up:** Why can iteration find a key that `get` misses?
    - **Takeaway:** Hashing finds candidates; equality establishes identity.

### Why can removal during for-each iteration fail?

??? question "Reveal answer"
    - **Structural mutation outside the iterator can invalidate its traversal contract.**
    - **Mechanism:** fail-fast iterators compare structural modification counters on selected operations. This is best-effort detection, not synchronization.
    - **Failure:** some modifications escape immediate detection; an unmodifiable collection instead throws on mutation. A concurrent collection has different traversal guarantees.
    - **Fix:** use `Iterator.remove`, `removeIf`, or build a filtered result under appropriate ownership. Do not catch `ConcurrentModificationException` as a concurrency strategy.
    - **Trade-off:** copy-on-write suits read-heavy, small collections but copies on writes; weakly consistent traversal does not provide a snapshot.
    - **Follow-up:** Is changing an element's fields a structural modification?
    - **Takeaway:** Pick traversal semantics before choosing the collection.

### Checked versus unchecked exceptions: where should translation happen?

Also relevant: [Spring Transactions](../spring-transactions/index.md)

??? question "Reveal answer"
    - **Translate errors at meaningful boundaries while preserving causes and recovery semantics.**
    - **Mechanism:** checked exceptions require handling or declaration; unchecked exceptions do not. Neither category automatically means recoverable or unrecoverable.
    - **Failure:** swallowing an exception converts failure into apparent success; indiscriminate wrapping destroys classification and rollback intent.
    - **Fix:** expose domain errors at application boundaries, retain causes, and configure rollback explicitly where checked failures must abort writes.
    - **Production:** classify validation, conflicts, transient dependency failures, and programming defects separately; log once with safe context.
    - **Follow-up:** Can a caught persistence failure still leave a transaction rollback-only?
    - **Takeaway:** Exception types are part of the behavioral contract.

### What do records and modern pattern matching improve, and what do they not solve?

Merged from: §2 modern Java + §17.11

??? question "Reveal answer"
    - **Records reduce value boilerplate; sealed types and patterns make closed decisions explicit.**
    - **Mechanism:** record components generate accessors and value methods. Compact constructors validate or copy components; Java 21 switches can exhaustively cover sealed alternatives.
    - **Failure:** mutable components undermine immutability; generated `toString` can reveal sensitive fields. Existing compiled clients do not magically recompile when a hierarchy evolves.
    - **Fix:** copy mutable inputs, design null handling, and review serialized compatibility independently of source exhaustiveness.
    - **Trade-off:** records fit values, not arbitrary entity inheritance or hidden mutable lifecycle state.
    - **Follow-up:** What happens when a pattern switch receives `null` without a null case?
    - **Takeaway:** Compiler assistance complements, rather than replaces, domain and compatibility design.

### How do erasure and PECS shape a reusable generic API?

??? question "Reveal answer"
    - **Use `extends` for producers, `super` for consumers, and explicit type metadata at serialization boundaries.**
    - **Mechanism:** compilation inserts casts and bridge methods; most parameterization is erased. Generic signatures can retain metadata, but an arbitrary object's `T` is not reified.
    - **Failure:** raw types defer errors until runtime; `Class<List>` cannot describe element types. Stringifying arbitrary cache keys creates collisions and ambiguous reconstruction.
    - **Fix:** use bounded wildcards, type tokens for parameterized values, and typed key codecs instead of unchecked casts.
    - **Trade-off:** variance improves caller flexibility but nested wildcards can obscure the domain API.
    - **Follow-up:** Why cannot you safely add a `Number` to `List<? extends Number>`?
    - **Takeaway:** Preserve type information where erasure crosses an external boundary.

### How should you reason about strings, interning, and concatenation costs?

??? question "Reveal answer"
    - **Strings are immutable values; repeated growing concatenation can still create quadratic copying.**
    - **Mechanism:** literals are interned; modern OpenJDK uses compact byte-based storage where applicable. Single-expression `+` uses optimized concatenation machinery.
    - **Failure:** `==` checks references, not content; interning unbounded user input introduces global retention and contention risks.
    - **Fix:** use `equals`, and use a locally owned `StringBuilder` for repeated accumulation. Bound large inputs before building responses.
    - **Production:** profile actual allocation before micro-optimizing; character count, UTF-16 units, Unicode code points, and encoded bytes differ.
    - **Follow-up:** Why is a substring not necessarily the memory leak it was on older JVMs?
    - **Takeaway:** Separate value semantics from storage and allocation details.

### Where does `Optional` clarify an API, and where does it hide errors?

??? question "Reveal answer"
    - **Use it to represent expected absence, not operational failure.**
    - **Mechanism:** `map` composes a possible value; `flatMap` avoids nesting; `orElseGet` evaluates a fallback lazily whereas an `orElse` argument is evaluated eagerly.
    - **Failure:** returning empty after a database timeout misreports failure as missing data. Unchecked `get` merely moves null-like failure elsewhere.
    - **Fix:** return empty collections for no elements; represent failures separately; favor ordinary required parameters over Optional parameters unless absence is genuinely part of the contract.
    - **Trade-off:** Optional fields complicate serialization and frameworks; it is value-based, not a lock or identity token.
    - **Follow-up:** What should a repository return when the dependency is unavailable?
    - **Takeaway:** Missing data and failed lookup are different outcomes.

### How do you make an immutable value safe for shared caching?

??? question "Reveal answer"
    - **Eliminate observable mutation throughout the reachable value graph.**
    - **Mechanism:** final fields and non-overridable behavior prevent reassignment; defensive copies remove caller aliases. Records alone do not copy lists or arrays.
    - **Failure:** one caller mutates a cached list element and changes another request's response. A read-only view still reflects backing mutations.
    - **Fix:** copy on construction and access where necessary, use immutable elements, avoid constructor escape, and publish through a safe boundary.
    - **Trade-off:** copying costs memory and time; immutable sharing can then avoid repeated locking and copying. Measure retained size as well as entry count.
    - **Follow-up:** How would you make a record containing `byte[]` immutable?
    - **Takeaway:** Immutability is a property of aliases and reachable state.

### How should checked failures inside streams be handled?

??? question "Reveal answer"
    - **Choose fail-fast, explicit per-item results, or deliberate skipping according to the business contract.**
    - **Mechanism:** JDK function interfaces generally do not declare checked exceptions; adapters can wrap them while preserving causes. Evaluation fails at the terminal operation.
    - **Failure:** logging and dropping an order silently loses business work; sneaky throws hide the declared contract. Parallel workers may already have produced effects when failure propagates.
    - **Fix:** use `UncheckedIOException` for appropriate I/O failures, an explicit result type for imports, or a plain loop for complex recovery. Close `Files.lines` with try-with-resources.
    - **Production:** bound accumulated error reports, count rejected items, and restore interruption instead of swallowing it.
    - **Follow-up:** Does aborting a stream roll back earlier external side effects?
    - **Takeaway:** Error policy comes before pipeline syntax.

### How do lambda, method reference, anonymous class, named strategy, and enum differ?

??? question "Reveal answer"
    - **Choose the smallest representation that preserves behavior, state ownership, and testability.**
    - **Mechanism:** lambdas use lexical `this`; anonymous classes have their own instance. Method references may be static, bound, unbound, or constructor references.
    - **Failure:** capturing a mutable service or large request retains it in long-lived callbacks. Lambda identity and allocation reuse are not contractual guarantees.
    - **Fix:** use short stateless lambdas, named classes for meaningful configurable strategies, enums for closed stateless alternatives, and composition for combined predicates.
    - **Trade-off:** named types improve diagnostics and reuse but add ceremony. Avoid serializing lambdas as durable contracts.
    - **Follow-up:** When is a bound method reference's receiver evaluated?
    - **Takeaway:** Concise syntax does not remove lifetime or state concerns.

### How do list factories, copies, and views differ?

??? question "Reveal answer"
    - **Unmodifiable means callers cannot mutate through that reference; it does not imply deep immutability.**
    - **Mechanism:** `unmodifiableList` is a live view; `copyOf` is an unmodifiable snapshot rejecting nulls. `Arrays.asList` is a fixed-size array-backed view allowing `set`.
    - **Failure:** a backing list changes under readers; mutable elements change inside a snapshot. Do not infer the mutability of `Collectors.toList` from today's implementation.
    - **Fix:** specify ownership, null policy, and snapshot semantics. Use `toCollection(ArrayList::new)` for guaranteed mutability; Java 21 `Stream.toList` is unmodifiable and permits null elements.
    - **Trade-off:** snapshots cost copying; views require controlled backing-state lifetime and synchronization.
    - **Follow-up:** Can a thread-safe wrapper make unsynchronized external writes to its backing list safe?
    - **Takeaway:** Distinguish a view, a shallow copy, and a deep immutable value.

### How do you prevent collector failures and nondeterministic aggregation?

??? question "Reveal answer"
    - **Define duplicate, null, ordering, and merge semantics explicitly.**
    - **Mechanism:** `toMap` without a merge function rejects duplicate keys; collectors combine partial results during parallel reduction and require compatible associative operations.
    - **Failure:** a last-write-wins merge silently discards orders; subtraction is not an associative reduction; null values can fail collection.
    - **Fix:** reject duplicates intentionally or choose a domain-valid merge; select a map supplier for ordering. Use `groupingBy` with downstream collectors for grouped summaries.
    - **Production:** bound group cardinality and input volume; `teeing` avoids separate traversals but not the memory cost of its downstream collectors.
    - **Follow-up:** What changes when `groupingByConcurrent` is used with ordered input?
    - **Takeaway:** Collection syntax must preserve the domain's aggregation rules.

### Are `merge` and `computeIfAbsent` enough to make a multimap thread-safe?

Also relevant: [Concurrency](../concurrency/index.md)

??? question "Reveal answer"
    - **Atomic map updates do not make mutable values or multi-key invariants atomic.**
    - **Mechanism:** a concurrent map can atomically install a list reference; adding to that ordinary `ArrayList` afterward is a separate unsafe operation.
    - **Failure:** concurrent adds lose data or corrupt the list. Plain `HashMap` default methods provide no concurrency protection at all.
    - **Fix:** use immutable replacement under `compute`, a concurrent value collection, or an enclosing lock covering the whole invariant.
    - **Trade-off:** immutable replacement copies values; coarse locks serialize writers; concurrent values have their own weaker iteration guarantees.
    - **Follow-up:** How would removal of the key race with an add to its previous list?
    - **Takeaway:** Thread safety must include the objects stored inside the map.

### How do try-with-resources and suppressed exceptions preserve failure information?

??? question "Reveal answer"
    - **Resources close in reverse acquisition order; close failures are suppressed behind an earlier body failure.**
    - **Mechanism:** generated cleanup preserves the primary exception and attaches secondary exceptions through `getSuppressed`. Earlier resources also close if later initialization fails.
    - **Failure:** returning from `finally` discards errors; manually closing one resource may prevent another from closing. A successful query can still fail during cleanup.
    - **Fix:** use try-with-resources for owned resources and preserve the complete exception chain in boundary logging.
    - **Production:** transaction-aware connection ownership may belong to Spring, so use its data-access APIs rather than closing unrelated thread-bound resources manually.
    - **Follow-up:** Who owns an input stream returned by an API?
    - **Takeaway:** Resource ownership and error ownership must both be explicit.

### How do money, time, and boxed equality cause production bugs?

??? question "Reveal answer"
    - **Make units, precision, identity, and time zones explicit at boundaries.**
    - **Mechanism:** `BigDecimal.equals` includes scale; `compareTo` compares numeric value. Binary floating point cannot exactly represent many decimal fractions; boxed `==` compares references.
    - **Failure:** scale differences split hash keys; minor-unit arithmetic overflows; local timestamps become ambiguous around DST. Integer cache ranges must not drive correctness.
    - **Fix:** use explicit currency and rounding rules, checked arithmetic, value equality, `Instant` for timeline events, and injected `Clock` for tests.
    - **Trade-off:** minor units simplify fixed-scale currencies but not every asset; future local schedules need a zone and recurrence rules, not only an Instant.
    - **Follow-up:** How should a system handle a nonexistent local time during a DST transition?
    - **Takeaway:** Model domain meaning before choosing a primitive representation.

### How do you build a deterministic comparator for sorting and pagination?

??? question "Reveal answer"
    - **Specify null handling, direction, and a unique stable tie-breaker.**
    - **Mechanism:** comparator chains apply the next comparison only on ties. Reversing the entire chain differs from reversing only one component.
    - **Failure:** equal timestamps reorder across pages; subtraction-based comparisons overflow; a comparator inconsistent with equality changes sorted-set membership.
    - **Fix:** use `comparing`, primitive specializations, and explicit `nullsFirst`/`nullsLast`. Match database ordering and cursor predicates, including collation and null semantics.
    - **Trade-off:** stable sorting preserves input ties, but distributed database results need their own total ordering.
    - **Follow-up:** Why does deterministic ordering alone not guarantee snapshot-consistent pagination?
    - **Takeaway:** Stable order and stable data are separate requirements.

### Sequential stream, parallel stream, or explicit task executor for a production workload?

Also relevant: [Concurrency](../concurrency/index.md)

??? question "Reveal answer"
    - **Choose a concurrency model from workload cost, ordering, cancellation, and resource ownership.**
    - **Mechanism:** a sequential stream runs on the caller; a parallel stream splits work and combines results, commonly using shared fork-join resources. An explicit executor gives control over admission and isolation.
    - **Failure:** blocking HTTP calls in parallel streams consume shared workers; mutating one external ArrayList races. Parallelism overhead exceeds useful work for small inputs or poor splitting.
    - **Fix:** use pure associative reductions for sufficiently large CPU-bound tasks; use a bounded executor or admission-controlled virtual threads for blocking calls with client-level deadlines. Preserve order only when the contract needs it.
    - **Trade-off:** more threads do not accelerate CPU work beyond available capacity; parallel processing changes failure timing and does not propagate a Spring transaction to workers.

        | Workload | Starting choice | Evidence required before changing |
        |---|---|---|
        | Small in-memory transformation | Loop or sequential stream | Readability and measured allocation/latency |
        | Large splittable CPU reduction | Sequential baseline, then evaluate parallel | Speedup under container CPU limits and concurrent requests |
        | Blocking remote calls | Explicit concurrency with bounded admission | Downstream capacity, deadlines, cancellation, context |
        | Ordered writes with partial failure | Explicit workflow and transactions | Invariants, idempotency, recovery behavior |

    - **Follow-up:** Can another request's common-pool work change this endpoint's tail latency?
    - **Takeaway:** Parallel syntax is not a capacity or isolation strategy.

### How would you prove whether a loop or stream is faster without misleading the team?

??? question "Reveal answer"
    - **Benchmark equivalent semantics, then validate the result in the real service.**
    - **Mechanism:** a microbenchmark needs warm-up, multiple forks, consumed results, and realistic sizes/types; JIT dead-code elimination, constant folding, and allocation elimination can invalidate naive timing.
    - **Failure:** comparing a primitive loop with a boxed stream or ordered collection with an unordered reduction measures different contracts. One elapsed-time measurement includes startup and machine noise.
    - **Fix:** use a proper benchmark harness such as JMH when available, include primitive/object variants and input distributions, inspect allocation and GC, and report uncertainty. Do not add a dependency solely for this prose comparison.
    - **Production:** validate throughput and p95/p99 at the same offered workload; a microsecond improvement can be irrelevant beside pool waits or database latency.
    - **Follow-up:** Does the fastest isolated option allocate more and worsen fleet-wide latency under concurrency?
    - **Takeaway:** Performance claims require equivalent work and representative evidence.


## Related

- [Concepts](/topics/core-java/concepts.md)
- [Code review](/topics/core-java/code-review.md)

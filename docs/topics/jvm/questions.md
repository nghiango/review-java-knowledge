# JVM Interview Questions

## Concept coverage map

This maps substantive headings in [concepts.md](/topics/jvm/concepts.md) to existing questions.
Structural headings inherit their subtopic's mapping. Coverage is **interview-level**, not a
claim to exhaust every JVM detail or an indicator of personal study progress.

**Current status:** all **34 mapped headings are Covered** at interview level (0 Partial,
0 Missing). Ten focused additions ([Q31](#q31)–[Q40](#q40)) address the previously partial or
missing areas; related headings share a question where appropriate. **Covered** means a focused
question addresses the concept; **Partial** means only a broad answer, follow-up, or incomplete
mechanism; **Missing** means no focused treatment. Practice Q&A remains supplementary material;
its legacy formatting is not certified here. Models and JVM probes below illustrate mechanisms,
not measured native-image performance or guarantees about when GC will run.

??? note "Expand the concept-to-question matrix"

    | Concept subsection | Current status | Question to study now / remaining gap |
    |---|---|---|
    | [JVM, JRE, and JDK](concepts.md#jvm-jre-and-jdk) | Covered | [JVM, JRE, and JDK differences](#what-is-the-difference-between-jvm-jre-and-jdk) |
    | [Runtime data areas](concepts.md#runtime-data-areas) | Covered | [Stack and heap](#how-is-jvm-memory-divided-between-stack-and-heap), [Metaspace](#what-is-metaspace-and-how-does-it-differ-from-permgen), and [process memory budget](#what-belongs-in-a-jvm-container-memory-budget) |
    | [Java Heap](concepts.md#1-java-heap) | Covered | [Stack and heap](#how-is-jvm-memory-divided-between-stack-and-heap) |
    | [Metaspace](concepts.md#2-metaspace) | Covered | [Metaspace versus PermGen](#what-is-metaspace-and-how-does-it-differ-from-permgen) |
    | [Java Thread Stacks](concepts.md#3-java-thread-stacks) | Covered | [Frames, operand stack, and recursion](#q31) |
    | [Code Cache](concepts.md#4-code-cache) | Covered | [Code Cache pressure](#q32) |
    | [Native / Direct Memory](concepts.md#5-native-direct-memory) | Covered | [Low-heap off-heap OOM](#outofmemoryerror-occurs-while-java-heap-occupancy-is-only-20-of-max-heap-diagnose-it) |
    | [Object allocation, TLABs, and escape analysis](concepts.md#object-allocation-tlabs-and-escape-analysis) | Covered | [TLABs and scalar replacement](#what-is-a-tlab-and-how-does-escape-analysis-enable-scalar-replacement) |
    | [JIT compilation and tiered execution](concepts.md#jit-compilation-and-tiered-execution) | Covered | [Tiered compilation and deoptimization](#how-does-tiered-compilation-c1-vs-c2-and-deoptimization-work) |
    | [JIT vs AOT compilation flows](concepts.md#jit-vs-aot-compilation-flows) | Covered | [Deployment models and compilation flows](#q33) |
    | [What the closed-world assumption costs](concepts.md#what-the-closed-world-assumption-costs) | Covered | [Native reachability and dynamic features](#q33) |
    | [JIT/AOT trade-offs](concepts.md#trade-offs) | Covered | [Deployment-model trade-offs](#q33) |
    | [Middle grounds](concepts.md#middle-grounds) | Covered | [CDS, CRaC, Spring AOT, and Leyden](#q33) |
    | [Garbage collection and the generational hypothesis](concepts.md#garbage-collection-and-the-generational-hypothesis) | Covered | [Weak Generational Hypothesis](#how-does-the-weak-generational-hypothesis-shape-gc-design) |
    | [HotSpot Collectors in Java 21](concepts.md#hotspot-collectors-in-java-21) | Covered | [Five-collector selection and measurement](#q34) |
    | [GC Roots and Reachability](concepts.md#gc-roots-and-reachability) | Covered | [GC roots and reachability](#what-is-a-garbage-collection-root-and-object-reachability) |
    | [Reference strength: strong, soft, weak, phantom](concepts.md#reference-strength-strong-soft-weak-phantom) | Covered | [ReferenceQueue and Cleaner lifecycle](#q35) |
    | [Memory leaks in a garbage-collected language](concepts.md#memory-leaks-in-a-garbage-collected-language) | Covered | [Memory diagnosis](/topics/jvm/questions.md#memory-grows-and-pods-die-how-do-you-distinguish-a-leak-heap-pressure-and-native-exhaustion), [cache retention](#memory-grows-continuously-over-days-and-gc-pauses-degrade-latency), and [listener retention](#asynchronous-task-workers-leak-memory-and-retain-tenant-listeners) |
    | [Error taxonomy: OOM and StackOverflow](concepts.md#error-taxonomy-oom-and-stackoverflow) | Covered | [OOM taxonomy](#what-are-the-different-types-and-causes-of-outofmemoryerror) and [StackOverflowError diagnosis](#q31) |
    | [Container memory dynamics](concepts.md#container-memory-dynamics) | Covered | [Container memory budget](#what-belongs-in-a-jvm-container-memory-budget) and [OOMKill diagnosis](#a-containerized-java-service-is-killed-by-linux-oomkiller-exit-137-despite-xmx-being-50-of-container-limit-diagnose-it) |
    | [Diagnostic commands](concepts.md#diagnostic-commands) | Covered | [Safe command workflow](#q36) |
    | [Class loading and lifecycle](concepts.md#class-loading-and-lifecycle) | Covered | [Loading and linking phases](#what-are-the-phases-of-the-class-loading-and-linking-lifecycle) |
    | [Class initialization triggers](concepts.md#class-initialization-triggers) | Covered | [Initialization triggers](#what-events-trigger-class-initialization-in-the-jvm) |
    | [Class loader hierarchy and parent delegation](concepts.md#class-loader-hierarchy-and-parent-delegation) | Covered | [Loader hierarchy](#how-does-the-class-loader-hierarchy-and-parent-delegation-work) |
    | [ClassLoader leaks in modular applications](concepts.md#classloader-leaks-in-modular-applications) | Covered | [Redeployment retention](#heap-climbs-steadily-after-each-application-redeployment-while-business-data-is-flat-diagnose-it) |
    | [Bytecode execution and stack frames](concepts.md#bytecode-execution-and-stack-frames) | Covered | [Operand-stack walkthrough](#q31) |
    | [JIT optimizations and deoptimization](concepts.md#jit-optimizations-and-deoptimization) | Covered | [Tiered compilation](#how-does-tiered-compilation-c1-vs-c2-and-deoptimization-work), [escape analysis](#what-is-a-tlab-and-how-does-escape-analysis-enable-scalar-replacement), and [polymorphic dispatch](#high-throughput-microservice-suffers-severe-jit-performance-cliffs-on-polymorphic-dispatch-diagnose-and-redesign-it) |
    | [Generational GC algorithms and mechanics](concepts.md#generational-gc-algorithms-and-mechanics) | Covered | [Survivor copying and tenuring](#q38) |
    | [Tri-color marking](concepts.md#tri-color-marking) | Covered | [Marking invariants and barriers](#q37) |
    | [Remembered Sets and Card Tables](concepts.md#remembered-sets-rset-and-card-tables) | Covered | [G1 regions and remembered sets](#how-does-g1-gc-organize-memory-regions-and-remembered-sets) |
    | [Premature promotion and tenuring](concepts.md#premature-promotion-and-tenuring) | Covered | [Promotion versus retention](#q38) |
    | [Compressed oops and the 32 GB threshold](concepts.md#compressed-oops-and-the-32-gb-threshold) | Covered | [Reference width and alignment](#q39) |
    | [Safepoints and thread coordination](concepts.md#safepoints-and-thread-coordination) | Covered | [STW pauses](#what-is-a-stop-the-world-stw-pause-in-garbage-collection) and [time-to-safepoint diagnosis](#p999-latency-spikes-correlate-with-stop-the-world-safepoint-sync-pauses-diagnose-and-tune-it) |
    | [JVM specification vs HotSpot implementation](concepts.md#jvm-specification-vs-hotspot-implementation) | Covered | [Portable contracts versus VM choices](#q40) |

<!-- --8<-- [start:basic] -->
## Basic

### What is the difference between JVM, JRE, and JDK?

??? question "Reveal answer"

    **Short Answer:** The JVM is the runtime virtual machine executing bytecode. The JRE includes the JVM plus runtime libraries. The JDK is the complete development kit including compiler, debugger, and diagnostic tools (`jcmd`, `jfr`, `javap`). [Concept](/topics/jvm/concepts.md#jvm-jre-and-jdk)

    ??? example "Example"

        ```java
        --8<-- "modules/02-jvm/src/examples/java/lab/jvm/questions/Q01JvmJreJdkExample.java"
        ```

### What is Java bytecode and how does the JVM execute it?

??? question "Reveal answer"

    **Short Answer:** Bytecode is the intermediate, stack-based instruction set produced by `javac`. The JVM executes it via an interpreter and compiles hot paths into native machine code using JIT compilers. [Concept](/topics/jvm/concepts.md#jit-compilation-and-tiered-execution)

    ??? example "Example"

        ```java
        --8<-- "modules/02-jvm/src/examples/java/lab/jvm/questions/Q02BytecodeExecutionExample.java"
        ```

### How is JVM memory divided between Stack and Heap?

??? question "Reveal answer"

    **Short Answer:** Heap is shared across all threads storing object instances and arrays, managed by GC. Stacks are per-thread storing stack frames (local variables, operand stacks, return links), reclaimed automatically when methods return. [Concept](/topics/jvm/concepts.md#runtime-data-areas)

    ??? example "Example"

        ```java
        --8<-- "modules/02-jvm/src/examples/java/lab/jvm/questions/Q03StackVsHeapExample.java"
        ```

### What is Metaspace and how does it differ from PermGen?

??? question "Reveal answer"

    **Short Answer:** Metaspace stores class metadata in off-heap native memory (introduced in Java 8), expanding dynamically by default up to system memory limits. PermGen was fixed-size contiguous heap space that frequently threw `OOM: PermGen space`. [Concept](/topics/jvm/concepts.md#runtime-data-areas)

    ??? example "Example"

        ```java
        --8<-- "modules/02-jvm/src/examples/java/lab/jvm/questions/Q04MetaspaceMemoryExample.java"
        ```

### How does the class loader hierarchy and parent delegation work?

??? question "Reveal answer"

    **Short Answer:** Class loaders delegate loading requests to their parent before attempting to load locally (Bootstrap $\to$ Platform $\to$ Application $\to$ Custom). This prevents application classes from overriding trusted core system classes like `java.lang.String`. [Internals](/topics/jvm/concepts.md#class-loader-hierarchy-and-parent-delegation)

    ??? example "Example"

        ```java
        --8<-- "modules/02-jvm/src/examples/java/lab/jvm/questions/Q05ClassLoaderDelegationExample.java"
        ```

### What is the role of the Just-In-Time (JIT) compiler?

??? question "Reveal answer"

    **Short Answer:** The JIT compiler profiles running bytecode to identify "hot" methods and loops, compiling them into optimized native machine code at runtime with inlining, loop unrolling, and dead code elimination. [Internals](/topics/jvm/concepts.md#jit-optimizations-and-deoptimization)

    ??? example "Example"

        ```java
        --8<-- "modules/02-jvm/src/examples/java/lab/jvm/questions/Q06JitCompilationExample.java"
        ```

### What is a Garbage Collection root and object reachability?

??? question "Reveal answer"

    **Short Answer:** A GC Root is an object directly accessible from outside the heap (thread stack variables, JNI references, loaded class static fields). An object is retained if a chain of strong references leads back to a live GC root. [Concept](/topics/jvm/concepts.md#gc-roots-and-reachability)

    ??? example "Example"

        ```java
        --8<-- "modules/02-jvm/src/examples/java/lab/jvm/questions/Q07GcRootsReachabilityExample.java"
        ```

### What is a Stop-The-World (STW) pause in garbage collection?

??? question "Reveal answer"

    **Short Answer:** A pause where all application threads are halted at safepoints to allow the GC engine to safely mutate reference graphs, scan root references, or compact memory regions without concurrent race conditions. [Internals](/topics/jvm/concepts.md#safepoints-and-thread-coordination)

    ??? example "Example"

        ```java
        --8<-- "modules/02-jvm/src/examples/java/lab/jvm/questions/Q08StopTheWorldPauseExample.java"
        ```

<!-- --8<-- [end:basic] -->

<!-- --8<-- [start:intermediate] -->
## Intermediate

### What are the phases of the class loading and linking lifecycle?

??? question "Reveal answer"

    **Short Answer:** Loading (reading byte stream into `Class` object), Linking (Verification, Preparation allocating default static field values, Resolution of symbolic references), and Initialization (`<clinit>` execution). [Internals](/topics/jvm/concepts.md#class-loading-and-lifecycle)

    ??? example "Example"

        ```java
        --8<-- "modules/02-jvm/src/examples/java/lab/jvm/questions/Q09ClassLoadingLifecycleExample.java"
        ```

### What events trigger class initialization in the JVM?

??? question "Reveal answer"

    **Short Answer:** Direct instantiation (`new`), accessing/mutating a non-constant static field, calling a static method, reflective loading with `initialize=true`, or subclass initialization. Accessing compile-time constants (`static final`) does not trigger initialization. [Internals](/topics/jvm/concepts.md#class-initialization-triggers)

    ??? example "Example"

        ```java
        --8<-- "modules/02-jvm/src/examples/java/lab/jvm/questions/Q10ClassInitializationTriggersExample.java"
        ```

### What is a TLAB and how does Escape Analysis enable scalar replacement?

??? question "Reveal answer"

    **Short Answer:** A TLAB (Thread-Local Allocation Buffer) allows fast bump-the-pointer heap allocations in Eden without cross-thread lock contention. Escape Analysis detects objects that do not escape method scope, allowing scalar replacement directly onto stack frames or CPU registers. [Concept](/topics/jvm/concepts.md#object-allocation-tlabs-and-escape-analysis)

    ??? example "Example"

        ```java
        --8<-- "modules/02-jvm/src/examples/java/lab/jvm/questions/Q11TlabAndEscapeAnalysisExample.java"
        ```

### How does Tiered Compilation (C1 vs C2) and Deoptimization work?

??? question "Reveal answer"

    **Short Answer:** Tier 0 (Interpreter) starts instantly; C1 (Tiers 1–3) adds fast compilation and profiling; C2 (Tier 4) produces heavily optimized machine code. When optimistic profiling assumptions are violated by new class loading, deoptimization unwinds machine frames back to the interpreter. [Internals](/topics/jvm/concepts.md#jit-optimizations-and-deoptimization)

    ??? example "Example"

        ```java
        --8<-- "modules/02-jvm/src/examples/java/lab/jvm/questions/Q12TieredCompilationDeoptExample.java"
        ```

### How does the Weak Generational Hypothesis shape GC design?

??? question "Reveal answer"

    **Short Answer:** It observes that most objects die young. Memory is divided into Young (Eden, Survivors) and Old generations, allowing frequent, cheap minor collections on Eden without scanning long-lived Old generation objects. [Concept](/topics/jvm/concepts.md#garbage-collection-and-the-generational-hypothesis)

    ??? example "Example"

        ```java
        --8<-- "modules/02-jvm/src/examples/java/lab/jvm/questions/Q13GenerationalHypothesisExample.java"
        ```

### How does G1 GC organize memory regions and Remembered Sets?

??? question "Reveal answer"

    **Short Answer:** G1 divides the heap into 1 MB–32 MB equal regions dynamically assigned as Eden, Survivor, or Old. Remembered Sets (RSets) track Old-to-Young references using Card Tables, enabling independent regional collection without full-heap scans. [Internals](/topics/jvm/concepts.md#remembered-sets-rset-and-card-tables)

    ??? example "Example"

        ```java
        --8<-- "modules/02-jvm/src/examples/java/lab/jvm/questions/Q14G1RegionsAndRememberedSetsExample.java"
        ```

### When do you use a Thread Dump, Heap Dump, or Java Flight Recording (JFR)?

??? question "Reveal answer"

    **Short Answer:** Thread dumps diagnose deadlocks, thread pool exhaustion, and CPU spin. Heap dumps diagnose memory leaks and object retention trees. JFR provides low-overhead continuous event profiling (allocations, locks, I/O latency, GC pauses). [Concept](/topics/jvm/concepts.md#diagnostic-commands)

    ??? example "Example"

        ```java
        --8<-- "modules/02-jvm/src/examples/java/lab/jvm/questions/Q15DiagnosticToolsComparisonExample.java"
        ```

### What are the different types and causes of OutOfMemoryError?

??? question "Reveal answer"

    **Short Answer:** `Java heap space` (retained objects exceed `-Xmx`), `Metaspace` (classloader leaks), `Direct buffer memory` (off-heap NIO buffer leaks), `unable to create native thread` (OS thread limits), and `GC overhead limit exceeded` (>98% CPU in GC recovering <2% heap). [Concept](/topics/jvm/concepts.md#error-taxonomy-oom-and-stackoverflow)

    ??? example "Example"

        ```java
        --8<-- "modules/02-jvm/src/examples/java/lab/jvm/questions/Q16OutOfMemoryTaxonomyExample.java"
        ```

### What is Class Data Sharing (AppCDS) and how does it optimize microservice startup time?

??? question "Reveal answer"

    **Short Answer:** AppCDS dumps parsed class metadata into a memory-mapped archive (`.jsa`), bypassing class parsing, bytecode verification, and linking on subsequent launches to accelerate startup by 30–50%.

    **Internal Mechanism:** The JVM maps the `.jsa` archive into memory using OS `mmap`. Metadata pages are shared read-only across multiple JVM processes on the same host, reducing collective RSS memory footprint.

    **Common Mistake:** Attempting to use a CDS archive created with a different JVM build, classpath ordering, or JDK vendor patch version, which invalidates the archive checksum and triggers standard class loading. [Concepts](/topics/jvm/concepts.md#runtime-data-areas)

    ??? example "Example"

        ```java
        --8<-- "modules/02-jvm/src/examples/java/lab/jvm/questions/Q24ClassDataSharingExample.java"
        ```

### How does Generational ZGC achieve sub-millisecond GC pause times on large heaps?

??? question "Reveal answer"

    **Short Answer:** Generational ZGC separates young and old generations concurrently, using colored pointers (metadata in reference bits 42–45) and JIT-compiled load barriers to evacuate and relocate objects without global Stop-The-World compaction.

    **Internal Mechanism:** When an application thread dereferences an object pointer pointing into an evacuating page, the load barrier intercepts the access, resolves the forwarding pointer or relocates the object immediately (self-healing), allowing user threads to run concurrently during collection.

    **Common Mistake:** Assuming ZGC has higher peak throughput than G1 or Parallel GC; concurrent load barriers and GC worker threads trade ~5–10% raw throughput for sub-millisecond latency guarantees. [Concepts](/topics/jvm/concepts.md#garbage-collection-and-the-generational-hypothesis)

    ??? example "Example"

        ```java
        --8<-- "modules/02-jvm/src/examples/java/lab/jvm/questions/Q25GenerationalZgcExample.java"
        ```

### How do local variables and the operand stack execute a method, and why can recursion overflow? { #q31 }

??? question "Reveal answer"

    **Short Answer:** Each method invocation has a frame with local-variable slots, an operand
    stack, and linkage to its runtime constant pool. Bytecode loads locals onto the operand stack,
    computes results, and stores or returns them. Deep recursion can exhaust the thread's stack
    even when plenty of heap remains.

    **Internal Mechanism:** In the example, `iload` pushes integer parameters, `imul` consumes two
    operands and pushes their product, `istore` saves the subtotal, and `iadd` adds delivery.
    `javap -c -v` shows instructions plus `stack` and `locals` limits. Instance-method slot 0 is
    `this`; `long` and `double` use two local slots. JIT inlining and optimized machine frames need
    not physically resemble this abstract bytecode model. StackOverflowError is usually diagnosed
    from repeated frames in the exception trace; frame size and available stack determine the
    depth limit, not a universal recursion count.

    **Common Mistake:** Treating locals as exclusively primitives (they can hold references),
    assuming all source objects physically allocate on the heap after JIT optimization, or trying
    to fix unbounded recursion with `-Xmx`. Bound input depth or use an explicit heap-backed work
    queue; increasing `-Xss` costs per-thread memory and only postpones unbounded recursion.
    Do not deliberately exhaust a production worker or broadly catch Error and resume business work.

    ??? example "Example"

        ```java
        --8<-- "modules/02-jvm/src/examples/java/lab/jvm/questions/Q31StackFramesExample.java"
        ```

        ```bash
        javap -c -v -p -classpath modules/02-jvm/build/classes/java/examples lab.jvm.questions.Q31StackFramesExample
        ```

    **Links:** [Stack frames](/topics/jvm/concepts.md#bytecode-execution-and-stack-frames) ·
    [Error taxonomy](/topics/jvm/concepts.md#error-taxonomy-oom-and-stackoverflow).

### What lives in the Code Cache, and why can a full cache hurt throughput with a healthy heap? { #q32 }

??? question "Reveal answer"

    **Short Answer:** HotSpot stores JIT-generated machine code and runtime stubs in native Code
    Cache memory, not in the Java heap or Metaspace. Cache pressure can restrict compilation and
    force more interpreted or less-optimized execution without a Java heap OOM.

    **Internal Mechanism:** With segmented code heaps, HotSpot separates non-method code, profiled
    compiled methods, and non-profiled compiled methods. Compiled methods can become non-entrant
    after deoptimization and later be reclaimed when safe. Inspect MemoryPoolMXBeans and
    `jcmd <pid> Compiler.codecache`; correlate compiler-disabled/cache-full messages and compilation
    events with throughput before changing `-XX:ReservedCodeCacheSize`.

    **Common Mistake:** Increasing `-Xmx` to fix native code-cache pressure or confusing class
    metadata growth with generated machine code. A larger reservation is not equal to resident
    memory, but committed code pages still consume process/container headroom. Compilation flags
    and pool names are HotSpot details, not portable Java contracts.

    ??? example "Example"

        ```java
        --8<-- "modules/02-jvm/src/examples/java/lab/jvm/questions/Q32CodeCacheExample.java"
        ```

    **Links:** [Code Cache](/topics/jvm/concepts.md#4-code-cache) ·
    [JIT tiers](#how-does-tiered-compilation-c1-vs-c2-and-deoptimization-work).

### How do JIT, native-image AOT, CDS, CRaC, and Spring AOT differ when choosing a deployment model? { #q33 }

??? question "Reveal answer"

    **Short Answer:** HotSpot JIT optimizes during execution using live profiles; GraalVM Native
    Image compiles reachable application code ahead of time into an executable with its own runtime
    services. CDS shares class metadata, CRaC checkpoints a running JVM, and Spring AOT generates
    application wiring/hints. They shift different costs and are not interchangeable.

    **Internal Mechanism:** JIT flows from bytecode through interpretation/profiling to compiled
    hot paths and possible deoptimization. Native Image performs closed-world reachability analysis,
    builds machine code and an initial image heap, and retains GC/thread/runtime support rather than
    running a normal HotSpot tiered JIT. Runtime-selected reflective constructors/methods, resources,
    JNI, proxies, and serialization may require reachability metadata or framework hints. A class
    name supplied by external configuration may be invisible to analysis; native builds must test
    the real configured paths. New arbitrary bytecode plugins cannot simply be loaded as on HotSpot.

    | Approach | Benefit | Cost / constraint |
    |---|---|---|
    | HotSpot JIT | Adaptive optimization, dynamic loading, mature profiling | Warm-up, compiler CPU and memory |
    | Native Image AOT | Often lower startup latency and RSS | Longer builds, closed-world constraints; steady-state throughput must be measured, including PGO where used |
    | CDS/AppCDS | Reuses archived class metadata; can share mapped pages | Compatible archive/runtime/classpath required; does not restore a warmed application heap |
    | CRaC | Can preserve warmed code and application state | Requires supported runtime/OS plus coordinated close/reopen of files, sockets, credentials, and clocks |
    | Spring AOT | Generates bean-registration code and runtime hints | Build-time assumptions constrain dynamic configuration; can run on a JVM or support native compilation |
    | Leyden / newer-JDK AOT caches | Shifts selected JVM startup work earlier | Capabilities vary by JDK release; not a Java 21 baseline guarantee |

    **Common Mistake:** Claiming a native executable has no runtime/GC, guarantees lower peak
    throughput by a fixed percentage, or includes a general-purpose HotSpot JIT. A tracing-agent
    run observes only exercised paths, not every production configuration. Reflection with a
    statically known target may be discovered automatically; the example's default success on the
    JVM does not prove native metadata completeness. Benchmark cold start, warmed throughput,
    tail latency, CPU, RSS, and build/operational cost under the same limits before choosing.

    ??? example "Example"

        ```java
        --8<-- "modules/02-jvm/src/examples/java/lab/jvm/questions/Q33NativeReachabilityExample.java"
        ```

        This is a JVM reflection probe, not an executed native-image or CRaC test. To evaluate a
        native deployment, build with the chosen toolchain and test externally selected formatter
        classes, resources, and framework configurations with the required hints enabled.

    **Links:** [JIT/AOT flows](/topics/jvm/concepts.md#jit-vs-aot-compilation-flows) ·
    [Closed-world costs](/topics/jvm/concepts.md#what-the-closed-world-assumption-costs) ·
    [Startup alternatives](/topics/jvm/concepts.md#middle-grounds).

### When would you choose Serial, Parallel, G1, Generational ZGC, or Shenandoah on Java 21? { #q34 }

??? question "Reveal answer"

    **Short Answer:** Choose by measured service SLOs and resource constraints, not heap size
    alone. Serial favors simplicity on small workloads; Parallel favors throughput; G1 balances
    pause and throughput goals; ZGC and Shenandoah move more work concurrently to reduce pauses.

    **Internal Mechanism:** Serial uses one GC worker and STW collection; Parallel uses multiple
    workers during STW phases. G1 uses regions, concurrent marking, and STW evacuation of selected
    regions. Java 21 Generational ZGC uses colored pointers plus load/store barriers and concurrent
    relocation; Shenandoah uses concurrent evacuation and reference barriers. Neither concurrent
    collector eliminates STW phases, allocation stalls, or CPU/headroom requirements.

    | Collector | Java 21 launch selection | Check before adopting |
    |---|---|---|
    | Serial | `-XX:+UseSerialGC` | Small live set and tolerable pauses |
    | Parallel | `-XX:+UseParallelGC` | Throughput benefit versus worst-case pauses |
    | G1 | `-XX:+UseG1GC` | Allocation/promotion rates, region pressure, pause distribution |
    | Generational ZGC | `-XX:+UseZGC -XX:+ZGenerational` | Concurrent CPU/headroom and allocation stalls |
    | Shenandoah | `-XX:+UseShenandoahGC` | Vendor/build/platform availability and measured evacuation headroom |

    **Common Mistake:** Treating a GC pause target as an end-to-end latency guarantee, assuming
    every vendor ships every collector, or using Java 21 ZGC flags unchanged on newer JDKs.
    Compare cold and warmed representative loads with identical limits; report throughput, CPU,
    RSS, pauses, allocation stalls, and p99 latency. The example lists active beans only; it neither
    benchmarks collectors nor proves which other collectors the installed distribution supports.

    ??? example "Example"

        ```java
        --8<-- "modules/02-jvm/src/examples/java/lab/jvm/questions/Q34CollectorInventoryExample.java"
        ```

    **Links:** [Collector comparison](/topics/jvm/concepts.md#hotspot-collectors-in-java-21) ·
    [Allocation review](/topics/jvm/code-review.md#excessive-hot-path-allocation) ·
    [Allocation fix](/topics/jvm/solutions.md#allocation-conscious-metric-encoding).

### What do strong, soft, weak, and phantom references guarantee, and when should Cleaner run? { #q35 }

??? question "Reveal answer"

    **Short Answer:** Strong reachability retains an object; soft references support
    memory-sensitive retention; weak references do not prevent collection once stronger paths are
    gone; phantom references expose reclamation notification without returning the referent.
    Cleaner is a fallback for external-resource cleanup, not a timely substitute for explicit close.

    **Internal Mechanism:** Soft references are cleared at the collector's discretion in response
    to memory demand, with no portable LRU policy or useful TTL. Weak references are cleared when
    weak reachability is determined; their referents are not reclaimed merely because one weak
    reference exists. A ReferenceQueue receives reference objects after processing, not the original
    resources. PhantomReference.get always returns null. Retain reference objects so notifications
    can be handled. Cleaner's action must not capture the owner; otherwise it can keep that owner
    reachable. Explicit Cleanable.clean is idempotent and invokes cleanup at most once.

    **Common Mistake:** Depending on `System.gc()` or a deadline for clearing/enqueueing, using soft
    references as a bounded cache, or assuming WeakHashMap values are weak. A value can strongly
    retain its own key. ThreadLocal has a related weak-key/strong-value trap; remove scoped state
    explicitly. The example uses clear/enqueue/clean to test API semantics deterministically, not to
    claim actual GC occurred. Phantom cleanup is not dependent on resurrecting/finalizing an object.

    ??? example "Example"

        ```java
        --8<-- "modules/02-jvm/src/examples/java/lab/jvm/questions/Q35ReferenceLifecycleExample.java"
        ```

    **Links:** [Reference strengths](/topics/jvm/concepts.md#reference-strength-strong-soft-weak-phantom) ·
    [ThreadLocal review](/topics/jvm/code-review.md#threadlocal-pool-leak) ·
    [Scoped context fix](/topics/jvm/solutions.md#scoped-threadlocal-context).

### How would you collect bytecode, GC, thread, heap, and native-memory evidence safely? { #q36 }

??? question "Reveal answer"

    **Short Answer:** Start with symptoms, metrics, logs, and a time window; choose tools to test
    a hypothesis. `javap` explains class-file instructions, thread dumps explain execution/locking,
    JFR correlates sampled events, GC logs explain collection behavior, and heap/NMT evidence
    separates retained Java objects from tracked native allocations.

    **Internal Mechanism:** Run the example locally with `--wait` for an inspectable PID. Start
    NMT at JVM launch to get a useful baseline, then compare growth with `summary.diff`. NMT tracks
    JVM categories, not every third-party native allocation, so correlate with OS RSS/cgroup data.
    JFR event availability and overhead depend on JDK and recording settings. Use a matching JDK,
    proper attach permissions, disk budget, restricted output storage, and an approved replica.

    ??? example "Example"

        ```java
        --8<-- "modules/02-jvm/src/examples/java/lab/jvm/questions/Q36DiagnosticTargetExample.java"
        ```

        Local lab only; replace `<pid>` with the example's PID and choose protected output paths:

        ```bash
        java -XX:NativeMemoryTracking=summary -Xlog:gc*,safepoint=info -cp modules/02-jvm/build/classes/java/examples lab.jvm.questions.Q36DiagnosticTargetExample --wait
        javap -c -v -p -classpath modules/02-jvm/build/classes/java/examples lab.jvm.questions.Q31StackFramesExample
        jcmd <pid> Thread.print
        jcmd <pid> VM.native_memory baseline
        jcmd <pid> VM.native_memory summary.diff
        jcmd <pid> Compiler.codecache
        jcmd <pid> JFR.start name=lab settings=profile duration=30s filename=lab.jfr
        jcmd <pid> GC.class_histogram
        jcmd <pid> GC.heap_dump lab.hprof
        ```

    **Common Mistake:** Taking a heap dump first on a saturated production instance: dumps and
    histograms can pause execution, induce GC, consume disk, and expose secrets. `javap` cannot
    prove JIT machine-code layout; a single thread dump cannot establish a CPU trend. A successful
    attach command is evidence collection, not a diagnosis. Default example execution exits
    immediately; the interactive mode is opt-in.

    **Links:** [Diagnostic commands](/topics/jvm/concepts.md#diagnostic-commands) ·
    [Memory diagnosis](/topics/jvm/questions.md#memory-grows-and-pods-die-how-do-you-distinguish-a-leak-heap-pressure-and-native-exhaustion).

### What do white, grey, and black mean in GC marking, and why do concurrent mutations need barriers? { #q37 }

??? question "Reveal answer"

    **Short Answer:** White means undiscovered, grey means discovered but not fully scanned, and
    black means scanned. A sequential traversal shades roots grey, scans their outgoing edges,
    and turns them black. An unreachable cycle can remain white and be reclaimed.

    **Internal Mechanism:** If an application moves the sole edge to a white object into an already
    scanned black object while another edge disappears, a naive concurrent traversal can miss a live
    object. Collectors therefore maintain an appropriate marking invariant: incremental-update
    barriers can record newly inserted edges; snapshot-at-the-beginning barriers such as G1's record
    overwritten references to preserve the starting snapshot. These are distinct strategies, not
    one universal algorithm. SATB may retain floating garbage until a later cycle.

    **Common Mistake:** Confusing concurrent-marking barriers with generational card marking.
    Card tables/remembered sets identify incoming references for partial collections; marking
    barriers preserve reachability under mutation. Real collectors can combine barrier duties.
    The example models a sequential traversal only; it is not a replacement GC or proof of a
    concurrent barrier implementation.

    ??? example "Example"

        ```java
        --8<-- "modules/02-jvm/src/examples/java/lab/jvm/questions/Q37MarkingModelExample.java"
        ```

    **Links:** [Tri-color marking](/topics/jvm/concepts.md#tri-color-marking) ·
    [Card tables](/topics/jvm/concepts.md#remembered-sets-rset-and-card-tables) ·
    [Reachability](#what-is-a-garbage-collection-root-and-object-reachability).

### Why can short-lived objects be promoted early, and how would you distinguish promotion from a leak? { #q38 }

??? question "Reveal answer"

    **Short Answer:** Young survivors may be copied to survivor space, age across collections,
    and eventually be promoted to old regions. Survivor pressure and adaptive age thresholds can
    promote objects before a configured maximum age. Allocation lifetime relative to GC cadence
    matters more than whether application code calls an object temporary.

    **Internal Mechanism:** A copying collector evacuates live young objects; survivor capacity,
    object ages, and collector policy determine their destination. G1 also allocates humongous
    objects into contiguous old-generation regions when their aligned size exceeds half a region.
    They can be reclaimed during eligible young/concurrent-cycle processing, not only Full GC.
    The example creates a bounded retention window to inspect under GC logging; it does not force
    collection or guarantee any promotion on a particular machine.

    **Common Mistake:** Interpreting old-gen occupancy growth alone as a leak or assuming
    MaxTenuringThreshold is the actual age every object reaches. Correlate `-Xlog:gc*,gc+age=trace`
    with JFR allocation data and post-cycle live-set trends. Reduce unnecessary allocation/retention
    first; compare survivor/young sizing only with collector-specific evidence. Fixed `-Xmn` can
    constrain G1's adaptive pause control. Pools can retain more memory and add contention, so
    allocation pooling is not a default fix. Short-lived objects promoted to old gen may wait for
    old collection even though young collections remain cheap.

    ??? example "Example"

        ```java
        --8<-- "modules/02-jvm/src/examples/java/lab/jvm/questions/Q38PromotionWorkloadExample.java"
        ```

    **Links:** [Generational mechanics](/topics/jvm/concepts.md#generational-gc-algorithms-and-mechanics) ·
    [Tenuring](/topics/jvm/concepts.md#premature-promotion-and-tenuring) ·
    [Allocation review](/topics/jvm/code-review.md#excessive-hot-path-allocation) ·
    [Allocation fix](/topics/jvm/solutions.md#allocation-conscious-metric-encoding).

### Why can increasing the heap change object footprint, and is 32 GB a universal compressed-oops boundary? { #q39 }

??? question "Reveal answer"

    **Short Answer:** Compressed ordinary object pointers encode many heap references in 32 bits
    using a base and alignment shift. Disabling compression can increase reference-heavy object
    sizes, but the usable range depends on alignment, VM layout, and platform—not a universal
    exactly-32-GB switch.

    **Internal Mechanism:** With 8-byte alignment, a 32-bit scaled offset can address roughly
    32 GiB. Changing alignment can extend that range while increasing padding. Headers, reference
    width, array length, and alignment all affect footprint. Compressed class pointers are a
    separate mechanism; neither they nor compressed oops are JVM-spec requirements. The example
    reads actual HotSpot options and calculates the reference-slot difference for a hypothetical
    million references; it does not measure total object size.

    **Common Mistake:** Claiming a 40-GB heap always holds less than a 31-GB heap. The result depends
    on the object graph, headers, padding, GC headroom, and compression actually enabled. Compare
    runtime flags (`jcmd <pid> VM.flags -all`), representative heap histograms, live-set sizes,
    allocation, and latency before changing heap/alignment. Do not reserve huge heaps merely to
    demonstrate a boundary; inspect a normal small-heap run first.

    ??? example "Example"

        ```java
        --8<-- "modules/02-jvm/src/examples/java/lab/jvm/questions/Q39CompressedOopsExample.java"
        ```

    **Links:** [Compressed oops](/topics/jvm/concepts.md#compressed-oops-and-the-32-gb-threshold) ·
    [Container budget](/topics/jvm/questions.md#what-belongs-in-a-jvm-container-memory-budget).

### Which JVM behaviors are specification guarantees, and which are HotSpot implementation choices? { #q40 }

??? question "Reveal answer"

    **Short Answer:** The JVM specification defines class-file execution, abstract runtime areas,
    loading/linking/initialization, and instruction semantics. HotSpot chooses physical layouts,
    GC algorithms, TLABs, Metaspace, Code Cache organization, tiered compilation, and tuning flags.
    Java language semantics must survive those optimizations.

    **Internal Mechanism:** A JVM may interpret or compile as long as observable behavior obeys
    the specification. It may eliminate an allocation or inline frames without changing required
    results. The abstract method area does not mandate HotSpot's physical Metaspace layout; in
    particular static field values are not simply all stored in Metaspace. A logical stack frame
    in bytecode is not proof of an identical native machine frame.

    **Common Mistake:** Treating `-XX` options, default `-Xss`, exact TLAB sizes, GC region layouts,
    or collector bean names as portable Java contracts. Record vendor/version/options when
    diagnosing, check availability before applying flags, and rerun performance experiments after
    upgrades. The example contrasts stable integer semantics with implementation-specific VM and
    memory-pool names; it deliberately makes no assertion about the latter.

    ??? example "Example"

        ```java
        --8<-- "modules/02-jvm/src/examples/java/lab/jvm/questions/Q40VmContractExample.java"
        ```

    **Links:** [Specification versus HotSpot](/topics/jvm/concepts.md#jvm-specification-vs-hotspot-implementation) ·
    [Frame model](#q31) · [Code Cache](#q32).

<!-- --8<-- [end:intermediate] -->

<!-- --8<-- [start:senior] -->
## Senior

### Heap climbs steadily after each application redeployment while business data is flat. Diagnose it.

??? question "Reveal answer"

    **Short Answer:** Check for ClassLoader memory leaks caused by static references, ThreadLocals, or daemon threads retaining classes from undeployed modules.

    **Deep Explanation:** A `ClassLoader` instance holds references to every `Class<?>` it defines, each holding static state. If a long-lived parent context or system class retains even a single object or listener from the child application classloader, the entire class graph and its Metaspace/heap metadata cannot be reclaimed.

    **Internal Mechanism:** JVM root reachability pins the child `ClassLoader` as a live GC root.

    **Example:** [Static listener leak](/topics/jvm/code-review.md#static-listener-leak).

    **Common Mistake:** Increasing `-XX:MaxMetaspaceSize` or `-Xmx` which only delays eventual failure.

    **Production Consideration:** Implement explicit deregistration hooks in servlet/context destroy callbacks and inspect `jcmd <pid> VM.classloader_stats`.

    **Follow-up Questions:** How do you verify classloader unloading with `-Xlog:class+unload=info`?

    ??? example "Example"

        ```java
        --8<-- "modules/02-jvm/src/examples/java/lab/jvm/questions/Q17RedeployClassLoaderLeakExample.java"
        ```

### A user inherits another user's authentication context after an exception occurs. Diagnose it.

??? question "Reveal answer"

    **Short Answer:** A `ThreadLocal` storage was set at request start but not cleared in a `finally` or closeable block when an exception aborted execution, leaving stale state on the pooled thread.

    **Deep Explanation:** Worker thread pools (e.g. Tomcat/Jetty dispatchers) reuse threads indefinitely. `ThreadLocalMap` entries remain attached to the `Thread` instance. If an uncaught exception skips manual `ThreadLocal.remove()`, the next request handled by that worker inherits the previous request's identity.

    **Internal Mechanism:** `ThreadLocalMap` keys are weak references, but entry values are strong references held by the `Thread` instance as a GC root.

    **Example:** [ThreadLocal pool leak](/topics/jvm/code-review.md#threadlocal-pool-leak).

    **Common Mistake:** Setting `ThreadLocal` without an `AutoCloseable` scope or try-finally block.

    **Production Consideration:** Wrap context propagation in scoped handles (`ContextScope`) and verify isolation with thread pool test harnesses.

    **Follow-up Questions:** How do Java 21 Scoped Values improve upon ThreadLocal context isolation?

    ??? example "Example"

        ```java
        --8<-- "modules/02-jvm/src/examples/java/lab/jvm/questions/Q18ThreadLocalPollutionExample.java"
        ```

### Young GC frequency and CPU are high, but heap occupancy after collection remains low and flat. Redesign it.

??? question "Reveal answer"

    **Short Answer:** High young generation allocation churn in hot-path loops (e.g., regex compilation, intermediate string formatting, streams).

    **Deep Explanation:** When methods allocate high rates of short-lived objects, TLABs fill rapidly and trigger frequent Minor GCs. Because the objects die immediately, post-GC heap occupancy drops to baseline, but CPU is wasted on GC and memory allocation overhead.

    **Internal Mechanism:** JFR allocation events (`jdk.ObjectAllocationInNewTLAB`) pinpoint high-frequency call sites allocating transient byte arrays and objects.

    **Example:** [Excessive hot-path allocation](/topics/jvm/code-review.md#excessive-hot-path-allocation).

    **Common Mistake:** Increasing `-Xmx` or Old generation size, which does not solve high young allocation rate.

    **Production Consideration:** Replace `String.format`, regex compiling and stream pipelines on hot paths with precompiled patterns and single-pass `StringBuilder` buffers.

    **Follow-up Questions:** How does Escape Analysis with scalar replacement eliminate heap allocation?

    ??? example "Example"

        ```java
        --8<-- "modules/02-jvm/src/examples/java/lab/jvm/questions/Q19YoungGenChurnAllocationExample.java"
        ```

### OutOfMemoryError occurs while Java heap occupancy is only 20% of max heap. Diagnose it.

??? question "Reveal answer"

    **Short Answer:** Exhaustion of off-heap native memory areas: Metaspace, Direct ByteBuffers, or OS Native Threads.

    **Deep Explanation:** Java processes consume off-heap memory outside the heap. Direct buffers (`ByteBuffer.allocateDirect`), Metaspace class metadata, or allocating thousands of platform threads (`-Xss 1MB` per thread) exhaust native virtual memory even when heap usage is minimal.

    **Internal Mechanism:** Native memory allocations bypass GC triggers until explicit thresholds (`-XX:MaxDirectMemorySize`, `-XX:MaxMetaspaceSize`) or OS virtual memory limits fail.

    **Example:** [Container memory demo](/topics/jvm/concepts.md#container-memory-dynamics).

    **Common Mistake:** Looking only at heap usage metrics in Grafana while neglecting process RSS and native memory tracking.

    **Production Consideration:** Enable Native Memory Tracking (`-XX:NativeMemoryTracking=summary`) and inspect with `jcmd <pid> VM.native_memory baseline/detail`.

    **Follow-up Questions:** How do Java 21 Virtual Threads prevent native thread stack exhaustion?

    ??? example "Example"

        ```java
        --8<-- "modules/02-jvm/src/examples/java/lab/jvm/questions/Q20LowHeapOffHeapOomExample.java"
        ```

### A containerized Java service is killed by Linux OOMKiller (Exit 137) despite -Xmx being 50% of container limit. Diagnose it.

??? question "Reveal answer"

    **Short Answer:** Process RSS (Resident Set Size) exceeded cgroup memory limits due to unbudgeted native memory: Metaspace, Code Cache, thread stacks, Direct Buffers, and JVM overhead.

    **Deep Explanation:** Total process memory is $\text{Heap} + \text{Metaspace} + \text{CodeCache} + (\text{Threads} \times \text{StackSize}) + \text{DirectMemory} + \text{glibc malloc arena overhead}$. If a container has 1GB RAM and `-Xmx512m` is set, 300 threads ($\approx 300\text{MB}$) plus 150MB Metaspace easily pushes total RSS beyond 1GB, causing Linux OOMKiller to send `SIGKILL (137)`.

    **Internal Mechanism:** Linux cgroup memory subsystem detects limit violation and immediately terminates the highest OOM-score process without JVM crash dump.

    **Example:** [Container memory sizing](/topics/jvm/concepts.md#container-memory-dynamics).

    **Common Mistake:** Assuming `-Xmx` defines the maximum process memory.

    **Production Consideration:** Budget container memory using `-XX:MaxRAMPercentage=60-70%`, tune thread pools, cap direct memory, and set `MALLOC_ARENA_MAX=2` to limit glibc fragmentation.

    **Follow-up Questions:** How does cgroups v2 memory controller notify container runtimes before OOMKill?

    ??? example "Example"

        ```java
        --8<-- "modules/02-jvm/src/examples/java/lab/jvm/questions/Q21ContainerOomKillBudgetExample.java"
        ```

### High-throughput microservice suffers severe JIT performance cliffs on polymorphic dispatch. Diagnose and redesign it.

??? question "Reveal answer"

    **Short Answer:** Megamorphic call sites ($\ge 3$ concrete implementations invoked at the same call site) cause C2 inline caches to fail, preventing devirtualization, method inlining, and scalar replacement.

    **Deep Explanation:** When a call site is monomorphic (1 type) or bimorphic (2 types), the C2 compiler generates optimized direct branch checks and inlines target method bodies. Once 3 or more concrete classes are seen, the site becomes megamorphic, falling back to full vtable lookup (`invokevirtual`), disabling escape analysis and vectorization.

    **Internal Mechanism:** HotSpot inline caches track receiver classes in an internal IC stub; megamorphic transition invalidates the inline cache and routes dispatch through the receiver class's virtual method table.

    **Example:** [JIT inlining devirtualization](/topics/jvm/concepts.md#jit-compilation-and-tiered-execution).

    **Common Mistake:** Blaming GC or network latency when the root cause is CPU branch mispredictions and inlining failure on hot polymorphic paths.

    **Production Consideration:** Use Java Flight Recorder (JFR) `jdk.Compilation` and JITWatch to identify megamorphic call sites; split heterogeneous processing loops into type-specific batches or use pattern matching switch.

    **Follow-up Questions:**
    - How does pattern matching switch compile down to avoid megamorphic vtable degradation? See [Core Java: Pattern Matching Switch](/topics/core-java/questions.md#how-do-pattern-matching-for-switch-and-record-patterns-enhance-type-safety-and-exhaustiveness)
    - What CPU profiling tools measure branch mispredictions and instructions per cycle (IPC)? See [Performance: Hardware Counters and Profiling](/topics/performance/questions.md)

    ??? example "Example"

        ```java
        --8<-- "modules/02-jvm/src/examples/java/lab/jvm/questions/Q26JitInliningDevirtualizationExample.java"
        ```

### Unbounded runtime dynamic proxy generation exhausts Metaspace memory. Diagnose and remediate it.

??? question "Reveal answer"

    **Short Answer:** Bytecode generation tools (CGLIB, ByteBuddy, dynamic proxies) create unique generated classes per invocation or tenant; if loaded into distinct classloaders without class unloading, Metaspace grows until `OutOfMemoryError: Metaspace`.

    **Deep Explanation:** Metaspace stores native class metadata (Klass structures, constant pools, vtables). Unlike the Java heap, a class cannot be collected individually; all classes defined by a `ClassLoader` remain in Metaspace until their defining `ClassLoader` is unreachable and collected.

    **Internal Mechanism:** If a framework instantiates a new `ClassLoader` for each generated proxy without reusing class definitions, native Metaspace allocations cannot be reclaimed by minor heap GCs.

    **Example:** [Metaspace memory architecture](/topics/jvm/concepts.md#2-metaspace).

    **Common Mistake:** Increasing `-XX:MaxMetaspaceSize` without caching generated proxy classes, merely postponing the inevitable OOM failure.

    **Production Consideration:** Always configure proxy enhancers to cache generated classes using static ClassLoader caches, and monitor `jvm.buffer.metaspace` metrics with alerting thresholds.

    **Follow-up Questions:**
    - How do Spring Core dynamic proxies handle class caching across application context reloads? See [Spring Core: Proxy Mechanisms](/topics/spring-core/questions.md#how-do-jdk-dynamic-proxies-differ-from-cglib-proxies-in-spring)
    - How does class identity and ClassCastException prevent cross-loader casting? See [Core Java: ClassLoader Isolation](/topics/core-java/questions.md#a-plugin-system-encounters-classcastexception-and-metaspace-leaks-during-dynamic-reloading-diagnose-and-redesign-it)

    ??? example "Example"

        ```java
        --8<-- "modules/02-jvm/src/examples/java/lab/jvm/questions/Q27MetaspaceBytecodeLeakExample.java"
        ```

### P99.9 latency spikes correlate with Stop-The-World safepoint sync pauses. Diagnose and tune it.

??? question "Reveal answer"

    **Short Answer:** Long-running threads failing to reach safepoint polling locations delay global Stop-The-World operations, causing "Time-To-Safepoint" (TTSP) stalls that manifest as unexplained p99.9 latency spikes.

    **Deep Explanation:** For operations like GC pauses, code deoptimization, or thread dumps, all application threads must yield at safepoints. If a single thread is stuck in an uncounted loop, JNI native method, or heavy page fault, all other paused threads wait, stalling request execution.

    **Internal Mechanism:** Modern JVMs insert safepoint polls at method entries, loop back-edges, and return instructions; Thread-Local Handshakes (JEP 312) allow per-thread callbacks without stopping the entire world.

    **Example:** [Safepoints and handshakes](/topics/jvm/concepts.md#garbage-collection-and-the-generational-hypothesis).

    **Common Mistake:** Diagnosing GC algorithm pause times without analyzing the Time-To-Safepoint (TTSP) delay preceding the GC cycle.

    **Production Consideration:** Inspect safepoint duration via `-Xlog:safepoint=debug` or JFR `jdk.SafepointBegin` and `jdk.SafepointWaitBlocked`; enable loop strip mining via `-XX:+UseCountedLoopSafepoints`.

    **Follow-up Questions:**
    - How do Java thread states transition when yielding at a safepoint poll? See [Concurrency: Thread Lifecycle States](/topics/concurrency/questions.md#what-are-the-six-thread-lifecycle-states-in-java)
    - What Micrometer and OpenTelemetry metrics track tail latency anomalies? See [Observability: Metrics and SLIs](/topics/observability/questions.md)

    ??? example "Example"

        ```java
        --8<-- "modules/02-jvm/src/examples/java/lab/jvm/questions/Q28SafepointPollingHandshakeExample.java"
        ```

<!-- --8<-- [end:senior] -->

<!-- --8<-- [start:scenarios] -->
## Scenarios

### Memory grows continuously over days and GC pauses degrade latency

??? question "Reveal answer"

    **Short Answer:** An in-memory cache lacks bounded eviction, retaining user-generated request keys and large values indefinitely.

    **Deep Explanation:** Using standard `ConcurrentHashMap` or unevicted static collections as caches accumulates entries indefinitely. As Old generation fills, G1/ZGC triggers frequent concurrent mark cycles, eventually degrading into Full GC STW pauses.

    **Internal Mechanism:** Retained cache entries survive multiple Minor GCs and tenure into Old generation as permanent GC roots.

    **Example:** [Unbounded template cache](/topics/jvm/code-review.md#unbounded-template-cache).

    **Common Mistake:** Implementing a cache with `ConcurrentHashMap` without bounding capacity or time-based expiry.

    **Production Consideration:** Use bounded LRU caches or production libraries like Caffeine with maximum size, weight, TTL/TTI expiration, and export eviction/hit-rate metrics.

    **Follow-up Questions:** How do you calculate maximum cache memory footprint from sample object sizes?

    ??? example "Example"

        ```java
        --8<-- "modules/02-jvm/src/examples/java/lab/jvm/questions/Q22UnboundedCacheGrowthScenarioExample.java"
        ```

### Asynchronous task workers leak memory and retain tenant listeners

??? question "Reveal answer"

    **Short Answer:** Event listeners registered during short-lived tenant operations are stored in static or long-lived registries without unregistration handles.

    **Deep Explanation:** Event listener patterns often attach lambdas capturing outer enclosing service instances. If registration does not return an `AutoCloseable` handle or hook into tenant shutdown lifecycle, listeners accumulate permanently in memory.

    **Internal Mechanism:** Strong reference chains from the static event registry keep outer tenant class instances and their dependent data structures reachable.

    **Example:** [Static listener leak](/topics/jvm/code-review.md#static-listener-leak).

    **Common Mistake:** Relying on weak references instead of explicit lifecycle management.

    **Production Consideration:** Always return an explicit `Registration` handle implementing `AutoCloseable` with idempotent closure and instance-scoped registries.

    **Follow-up Questions:** When would `WeakHashMap` or weak listener references be suitable versus explicit handles?

    ??? example "Example"

        ```java
        --8<-- "modules/02-jvm/src/examples/java/lab/jvm/questions/Q23StaticListenerRetentionScenarioExample.java"
        ```

### P99 latency spikes caused by safepoint stalls in long-running counted loops

??? question "Reveal answer"

    **Short Answer:** In HotSpot C2, integer counted loops have safepoint polls stripped during loop unrolling; if the loop iterates millions of times, any GC or deoptimization request stalls until the loop finishes.

    **Deep Explanation:** When another thread initiates a Stop-The-World event (such as young GC or thread dump), it sets the global safepoint poll page to inaccessible. Threads running normal code hit the safepoint immediately, but the thread inside an unrolled counted loop without polls continues executing, causing all other application threads to stay frozen waiting for it.

    **Internal Mechanism:** The Time-To-Safepoint (TTSP) metric surges while GC actual pause time remains low.

    **Example:** [Counted loop safepoint stalls](/topics/jvm/code-review.md).

    **Common Mistake:** Blaming database queries or external HTTP services when latency spikes occur uniformly across all endpoints due to a background batch thread executing an unpolled loop.

    **Production Consideration:** Enable `-XX:+UseCountedLoopSafepoints` (loop strip mining) in JDK 10+ to break large loops into outer loops with polls, or insert small method calls or blackholes inside hot loops.

    **Follow-up Questions:**
    - How do Virtual Threads interact with safepoint polls when performing CPU-heavy tasks? See [Concurrency: Virtual Threads Internals](/topics/concurrency/questions.md#how-do-java-21-virtual-threads-work-and-what-causes-carrier-thread-pinning)
    - How do you configure JFR to capture safepoint stall events with zero overhead? See [Performance: JFR Profiling](/topics/performance/questions.md)

    ??? example "Example"

        ```java
        --8<-- "modules/02-jvm/src/examples/java/lab/jvm/questions/Q29SafepointLoopStallScenarioExample.java"
        ```

### Container terminated by Linux OOMKiller (Exit 137) while Java heap remains under 40%

??? question "Reveal answer"

    **Short Answer:** Native memory allocated by unclosed native resources (`java.util.zip.Deflater`/`Inflater`, JNI bindings, or direct buffers) exceeds the container cgroup memory limit, triggering Linux kernel OOMKiller.

    **Deep Explanation:** Java classes wrapping native C libraries (like zlib via `Deflater`) allocate heap metadata that is tiny (a few bytes) but allocate megabytes of off-heap memory via native `malloc`. If application code omits `deflater.end()`, the memory is only freed when the finalizer/Cleaner runs, which never triggers because heap usage is low.

    **Internal Mechanism:** The Linux cgroup memory controller monitors total process RSS (Resident Set Size). When $\text{RSS} > \text{cgroup limit}$, the kernel sends `SIGKILL (137)` without producing an hs_err_pid crash log or heap dump.

    **Example:** [Native memory leak scenario](/topics/jvm/code-review.md).

    **Common Mistake:** Increasing container `-Xmx` or adding swap, which accelerates memory consumption without releasing native allocations.

    **Production Consideration:** Always manage native resources with `try-with-resources` or explicit `end()` calls; track native allocations with `-XX:NativeMemoryTracking=summary` (NMT) and alert on non-heap RSS growth.

    **Follow-up Questions:**
    - How do Docker container memory limits and cgroups v2 interact with JVM memory budgeting? See [Docker: Container Resource Limits](/topics/docker/questions.md)
    - How does DirectByteBuffer off-heap memory differ from JNI native malloc? See [Core Java: Direct Memory Leaks](/topics/core-java/questions.md#container-killed-by-os-oom-killer-despite-low-heap-occupancy-during-high-throughput-io)

    ??? example "Example"

        ```java
        --8<-- "modules/02-jvm/src/examples/java/lab/jvm/questions/Q30NativeMemoryExhaustionScenarioExample.java"
        ```

<!-- --8<-- [end:scenarios] -->

## Practice Q&A

Quick-recall questions. Answers are collapsed; think before revealing. The canonical
versions of these questions, with runnable example classes, live in the sections above.

### What belongs in a JVM container memory budget?

??? question "Reveal answer"
    - **Budget heap plus native memory and operating-system headroom.**
    - **Mechanism:** metaspace, code cache, direct buffers, platform-thread stacks, JVM structures, and libraries consume memory outside `-Xmx`. Stack reservation is not the same as committed resident memory.
    - **Failure:** a container can be killed while the Java heap is healthy. A universal 75% heap fraction is unsafe for some workloads.
    - **Fix:** measure RSS/cgroup usage, heap occupancy, thread counts, and Native Memory Tracking when enabled; tune headroom against peak behavior.
    - **Trade-off:** reducing heap increases GC pressure; increasing limits without fixing unbounded native allocations postpones failure.
    - **Follow-up:** Which native allocations are not fully explained by NMT?
    - **Takeaway:** The heap is only one part of the process.

### How do you choose G1, ZGC, or Parallel GC?

??? question "Reveal answer"
    - **Choose using pause, throughput, CPU, and memory evidence under representative load.**
    - **Mechanism:** G1 uses regions and concurrent marking; Java 21 offers generational ZGC as an option; Parallel GC emphasizes throughput with stop-the-world collection.
    - **Failure:** a pause target is not an SLO guarantee; low pauses can coexist with allocation stalls, CPU exhaustion, or poor end-to-end latency.
    - **Fix:** capture GC logs and JFR, distinguish retained heap from allocation rate, then compare collectors with the same warmed workload and resource limits.
    - **Trade-off:** concurrent collectors need CPU and headroom. Reduce excessive allocation or retention before blindly increasing heap size.
    - **Follow-up:** Why might p99 degrade despite shorter individual GC pauses?
    - **Takeaway:** Tune service outcomes, not one collector metric.

### Memory grows and pods die: how do you distinguish a leak, heap pressure, and native exhaustion?

Merged from: §3 memory diagnosis + §19.5

??? question "Reveal answer"
    - **Establish which memory boundary failed before capturing invasive diagnostics.**
    - **Mechanism:** retained heap rising after comparable full collection suggests retention; high allocation alone may be healthy. `OutOfMemoryError` also has native-thread, metaspace, and direct-memory variants.
    - **Diagnosis:** inspect exception detail and container events; exit 137 alone proves SIGKILL, not necessarily OOM. Compare histograms, heap trends, NMT, and thread/direct-buffer growth.
    - **Fix:** follow dominator paths to GC roots; bound caches, remove listeners, clear scoped state, and stream large results.
    - **Safety:** histograms and heap dumps can pause and contain secrets; collect on a safe replica with access-controlled storage and sufficient disk.
    - **Follow-up:** Why can high RSS persist after objects are collected?
    - **Takeaway:** Prove retention and identify its owner before increasing limits.

### CPU is saturated: how do you separate hot code, GC, and throttling?

Merged from: §3 CPU diagnosis + §19.4

??? question "Reveal answer"
    - **Correlate CPU consumption, completed work, profiles, and resource limits.**
    - **Mechanism:** CPU may be spent in application loops, allocation/GC, contention, or repeated retries. Container quotas can throttle bursts even below a misleading averaged CPU graph.
    - **Diagnosis:** compare pods and revisions; use JFR samples, allocation and GC events, throttling counters, and repeated thread dumps. OS thread-ID matching is platform-specific.
    - **Fix:** bound pathological input, remove quadratic scans, cap retries, or correct CPU requests/limits after measurement.
    - **Trade-off:** adding replicas helps parallelizable load, not one hot key or shared bottleneck; profiling has overhead and sampling blind spots.
    - **Follow-up:** How would you validate a regex-backtracking hypothesis without replaying harmful load into production?
    - **Takeaway:** Optimize the measured hot path, not the busiest-looking stack once.

### How does JIT warm-up affect deployment and benchmark design?

??? question "Reveal answer"
    - **A newly ready JVM may not yet have steady-state latency or throughput.**
    - **Mechanism:** tiered compilation uses runtime profiles for optimization; class loading, cache population, and connection establishment also contribute to cold behavior.
    - **Failure:** a probe succeeds before representative paths are warm; load tests mix startup and steady-state results or suffer deoptimization after workload changes.
    - **Fix:** measure cold and warm behavior separately; use representative warm-up, gradual traffic, and startup probes with explicit readiness criteria.
    - **Trade-off:** warming every path delays deployment; CDS or other startup techniques reduce selected costs, not every runtime dependency.
    - **Follow-up:** Why can a microbenchmark optimize away the work being measured?
    - **Takeaway:** Readiness, warm-up, and steady-state performance are different contracts.

### What are heap, stack, and metaspace, and how does each fail?

??? question "Reveal answer"
    - **Heap holds objects, each thread's stack holds call frames, metaspace holds class metadata — each has a distinct OOM.**
    - **Heap:** all object instances; managed by GC; sized by `-Xms`/`-Xmx`; fails with `OutOfMemoryError: Java heap space` (leak or undersized heap).
    - **Stack:** one per thread — frames with locals, operand refs, return addresses; a *reference* lives on the stack, the *object* on the heap. Fails with `StackOverflowError` (deep/unbounded recursion) or `OutOfMemoryError: unable to create native thread`.
    - **Metaspace:** class metadata (names, methods, constant pools) in native memory, bounded by `MaxMetaspaceSize`; grows with classloading — fails on classloader leaks (hot redeploys, dynamic proxies, script engines).
    - **Failure:** assuming `-Xmx` caps JVM memory — metaspace, thread stacks, direct buffers, JIT code cache, and GC internals all sit **outside** the heap, which is why RSS exceeds `-Xmx`.
    - **Takeaway:** pick the region before picking the flag — heap tuning cannot fix a metaspace or thread-stack leak.

### How does garbage collection actually work?

??? question "Reveal answer"
    - **GC reclaims objects unreachable from GC roots, mostly using the generational hypothesis.**
    - **Roots:** live references — thread stack locals, statics, JNI handles, active threads. Reachability, not reference counting, defines garbage (handles cycles).
    - **Generations:** most objects die young → **young gen** (eden + survivors) collected cheaply and often (minor GC); survivors age into **old gen**, collected rarely and expensively (major/full GC).
    - **Mechanics:** tracing collectors mark live objects, then sweep/compact; copying collectors move survivors between regions. Pauses exist (stop-the-world at safepoints) — modern collectors do most work concurrently.
    - **Failure:** allocation rate, not heap size alone, drives GC frequency; a single oversized live set or premature promotion turns minor GCs into full GCs.
    - **Takeaway:** GC cost ≈ live-object graph traversal + allocation churn — reduce garbage and steady live set, don't just raise `-Xmx`.

### How do you investigate an `OutOfMemoryError` in production?

??? question "Reveal answer"
    - **Read the OOM *type*, capture a heap dump, then find what retains memory — don't just restart.**
    - **Step 1 — classify:** `Java heap space` (leak/undersized), `Metaspace` (classloader leak), `unable to create native thread` (thread leak/OS limits), `Direct buffer memory` (off-heap), `GC overhead limit exceeded` (heap nearly full, GC thrashing).
    - **Step 2 — capture:** run with `-XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=...` *before* the incident; post-incident use `jmap -dump:live` or `jcmd GC.heap_dump`.
    - **Step 3 — analyze:** open in MAT/VisualVM — dominator tree for the largest retainer, path-to-GC-roots for *why* it's held (classic: unbounded caches, `ThreadLocal` in pooled threads, listeners never removed, static maps).
    - **Step 4 — correlate:** GC logs (`-Xlog:gc*`), container RSS vs heap (native leak if RSS ≫ heap+metaspace), recent deploys.
    - **Failure:** restarting without a dump loses the evidence and the leak returns; raising `-Xmx` only delays it.
    - **Takeaway:** the OOM message names the region; the heap dump's dominator tree names the culprit.


## Related

- [Concepts](concepts.md)
- [Code review](code-review.md)
- [Solutions](solutions.md)

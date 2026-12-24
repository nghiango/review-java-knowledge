# Core Java Interview Questions

## Concept coverage map

This maps the substantive headings included by [concepts.md](/topics/core-java/concepts.md)
to a primary interview question. Structural headings and repeated model answers inherit their
subtopic's mapping; headings about the same mechanism may share a question. The map tracks
**interview-level coverage**, not every API overload or proof of exhaustive expertise.

**Before this expansion:** Covered = a focused existing question; Partial = only a broad answer,
follow-up, or incomplete mechanism; Missing = no focused treatment found. Every Partial/Missing
row now links to a new question with its own executable example. Existing Practice Q&A remains
useful supplementary material; its legacy formatting is not certified by this map.

The initial audit mapped **142 headings**: 58 already covered, 69 partial, and 15 missing before this
expansion. Thirty new focused questions address the latter groups; related headings intentionally
share questions rather than duplicating answers. The subsequent comparator-consistency clarification
is also mapped below.

**Current status:** all **143 mapped headings are Covered** at interview level by the linked
questions (0 Partial, 0 Missing). **Covered** means a focused question addresses the concept;
**Partial** means only a broad answer, follow-up, or incomplete mechanism; **Missing** means no
focused question. The **Before** column preserves the historical audit, while **Current status**
shows coverage after the expansion and comparator clarification—not personal study progress.

??? note "Expand the concept-to-question matrix"

    | Concept subsection | Before | Current status | Question to study now |
    |---|---|---|---|
    | [JDK, JRE, and JVM](/topics/core-java/concepts.md#jdk-jre-and-jvm) | Covered | Covered | [How do the JDK, JRE, and JVM differ when building and deploying Java?](#how-do-the-jdk-jre-and-jvm-differ-when-building-and-deploying-java) |
    | [JDK (Java Development Kit)](/topics/core-java/concepts.md#jdk-java-development-kit) | Covered | Covered | [How do the JDK, JRE, and JVM differ when building and deploying Java?](#how-do-the-jdk-jre-and-jvm-differ-when-building-and-deploying-java) |
    | [JRE (Java Runtime Environment)](/topics/core-java/concepts.md#jre-java-runtime-environment) | Covered | Covered | [How do the JDK, JRE, and JVM differ when building and deploying Java?](#how-do-the-jdk-jre-and-jvm-differ-when-building-and-deploying-java) |
    | [JVM (Java Virtual Machine)](/topics/core-java/concepts.md#jvm-java-virtual-machine) | Covered | Covered | [How do the JDK, JRE, and JVM differ when building and deploying Java?](#how-do-the-jdk-jre-and-jvm-differ-when-building-and-deploying-java) |
    | [Object design and SOLID](/topics/core-java/concepts.md#object-design-and-solid) | Partial | Covered | [SRP and dependency direction](#q43) |
    | [Object-Oriented Principles](/topics/core-java/concepts.md#object-oriented-principles) | Covered | Covered | [How do the four OOP pillars protect business invariants?](#how-do-the-four-oop-pillars-protect-business-invariants) |
    | [SOLID Principles](/topics/core-java/concepts.md#solid-principles) | Partial | Covered | [SRP and dependency direction](#q43) |
    | [SRP - Single Responsibility Principle](/topics/core-java/concepts.md#srp-single-responsibility-principle) | Missing | Covered | [SRP and dependency direction](#q43) |
    | [OCP - Open/Closed Principle](/topics/core-java/concepts.md#ocp-openclosed-principle) | Missing | Covered | [OCP extension policy](#q44) |
    | [LSP - Liskov Substitution Principle](/topics/core-java/concepts.md#lsp-liskov-substitution-principle) | Missing | Covered | [Substitutability and capabilities](#q45) |
    | [ISP - Interface Segregation Principle](/topics/core-java/concepts.md#isp-interface-segregation-principle) | Missing | Covered | [Substitutability and capabilities](#q45) |
    | [DIP - Dependency Inversion Principle](/topics/core-java/concepts.md#dip-dependency-inversion-principle) | Missing | Covered | [SRP and dependency direction](#q43) |
    | [Equality, hashing and ordering](/topics/core-java/concepts.md#equality-hashing-and-ordering) | Covered | Covered | [What contract connects `equals` and `hashCode`?](#what-contract-connects-equals-and-hashcode) |
    | [The contract between `equals` and `hashCode`](/topics/core-java/concepts.md#the-contract-between-equals-and-hashcode) | Covered | Covered | [What contract connects `equals` and `hashCode`?](#what-contract-connects-equals-and-hashcode) |
    | [How HashMap uses equals and hashCode](/topics/core-java/concepts.md#how-hashmap-uses-equals-and-hashcode) | Covered | Covered | [How does HashMap find a key?](#how-does-hashmap-find-a-key) |
    | [Comparator consistency with equals](/topics/core-java/concepts.md#comparator-consistency-with-equals) | Partial | Covered | [Sorted collection equivalence](#why-should-comparator-usually-agree-with-equals) |
    | [Equality dispatch](/topics/core-java/concepts.md#equality-dispatch) | Covered | Covered | [Equality dispatch and symmetry](#q46) |
    | [Immutability and Java 21 data types](/topics/core-java/concepts.md#immutability-and-java-21-data-types) | Partial | Covered | [Defensive record construction](#q47) |
    | [Records, sealed classes, and pattern matching](/topics/core-java/concepts.md#records-sealed-classes-and-pattern-matching) | Covered | Covered | [How do pattern matching for switch and record patterns enhance type safety and exhaustiveness?](#how-do-pattern-matching-for-switch-and-record-patterns-enhance-type-safety-and-exhaustiveness) |
    | [Records](/topics/core-java/concepts.md#records) | Partial | Covered | [Defensive record construction](#q47) |
    | [Enums](/topics/core-java/concepts.md#enums) | Partial | Covered | [Enums and sealed-domain evolution](#q48) |
    | [Sealed types](/topics/core-java/concepts.md#sealed-types) | Partial | Covered | [Enums and sealed-domain evolution](#q48) |
    | [Pattern matching](/topics/core-java/concepts.md#pattern-matching) | Covered | Covered | [How do pattern matching for switch and record patterns enhance type safety and exhaustiveness?](#how-do-pattern-matching-for-switch-and-record-patterns-enhance-type-safety-and-exhaustiveness) |
    | [String, String Builders, and String Buffer](/topics/core-java/concepts.md#string-string-builders-and-string-buffer) | Partial | Covered | [String identity and canonicalization](#q49) |
    | [String - Immutable](/topics/core-java/concepts.md#string-immutable) | Partial | Covered | [String identity and canonicalization](#q49) |
    | [Why is String immutable?](/topics/core-java/concepts.md#why-is-string-immutable) | Partial | Covered | [String identity and canonicalization](#q49) |
    | [StringBuilder - Mutable, not thread-safe](/topics/core-java/concepts.md#stringbuilder-mutable-not-thread-safe) | Covered | Covered | [How should you reason about strings, interning, and concatenation costs?](#how-should-you-reason-about-strings-interning-and-concatenation-costs) |
    | [StringBuffer - Mutable, thread-safe](/topics/core-java/concepts.md#stringbuffer-mutable-thread-safe) | Partial | Covered | [Compound buffer operations](#q52) |
    | [String representation and pool](/topics/core-java/concepts.md#string-representation-and-pool) | Partial | Covered | [Canonicalization](#q49) |
    | [Text blocks (Java 15+)](/topics/core-java/concepts.md#text-blocks-java-15) | Missing | Covered | [Text-block whitespace and binding](#q51) |
    | [`static` and pass-by-value](/topics/core-java/concepts.md#static-and-pass-by-value) | Covered | Covered | [Why can a method mutate a supplied object but not replace the caller's reference?](#why-can-a-method-mutate-a-supplied-object-but-not-replace-the-callers-reference) |
    | [`static` — belonging to the class, not the instance](/topics/core-java/concepts.md#static-belonging-to-the-class-not-the-instance) | Partial | Covered | [Initialization and nesting](#q53) |
    | [Pass-by-value — the interview trap that never dies](/topics/core-java/concepts.md#pass-by-value-the-interview-trap-that-never-dies) | Covered | Covered | [Why can a method mutate a supplied object but not replace the caller's reference?](#why-can-a-method-mutate-a-supplied-object-but-not-replace-the-callers-reference) |
    | [`var` and `java.time`](/topics/core-java/concepts.md#var-and-javatime) | Covered | Covered | [Does var mean dynamic typing, and what does `new ArrayList<>()` infer with var?](#does-var-mean-dynamic-typing-and-what-does-new-arraylist-infer-with-var) |
    | [`var` — local type inference](/topics/core-java/concepts.md#var-local-type-inference) | Covered | Covered | [Does var mean dynamic typing, and what does `new ArrayList<>()` infer with var?](#does-var-mean-dynamic-typing-and-what-does-new-arraylist-infer-with-var) |
    | [`java.time` (JSR-310)](/topics/core-java/concepts.md#javatime-jsr-310) | Partial | Covered | [Time types and injected Clock](#q54) |
    | [final, finally, and finalize](/topics/core-java/concepts.md#final-finally-and-finalize) | Covered | Covered | [Can final or finally replace deterministic resource ownership?](#can-final-or-finally-replace-deterministic-resource-ownership) |
    | [final - Restrict modification](/topics/core-java/concepts.md#final-restrict-modification) | Covered | Covered | [Can final or finally replace deterministic resource ownership?](#can-final-or-finally-replace-deterministic-resource-ownership) |
    | [finally - Exception handling and cleanup](/topics/core-java/concepts.md#finally-exception-handling-and-cleanup) | Covered | Covered | [Can final or finally replace deterministic resource ownership?](#can-final-or-finally-replace-deterministic-resource-ownership) |
    | [finalize - Object cleanup (deprecated)](/topics/core-java/concepts.md#finalize-object-cleanup-deprecated) | Covered | Covered | [Can final or finally replace deterministic resource ownership?](#can-final-or-finally-replace-deterministic-resource-ownership) |
    | [Interface and Abstract Class](/topics/core-java/concepts.md#interface-and-abstract-class) | Covered | Covered | [What is the difference between an `interface` and an `abstract class` in Java? When would you choose one over the other?](#what-is-the-difference-between-an-interface-and-an-abstract-class-in-java-when-would-you-choose-one-over-the-other) |
    | [Interface](/topics/core-java/concepts.md#interface) | Covered | Covered | [What is the difference between an `interface` and an `abstract class` in Java? When would you choose one over the other?](#what-is-the-difference-between-an-interface-and-an-abstract-class-in-java-when-would-you-choose-one-over-the-other) |
    | [Default Methods](/topics/core-java/concepts.md#default-methods) | Missing | Covered | [Default/static/private interface methods](#q55) |
    | [Static Methods](/topics/core-java/concepts.md#static-methods) | Missing | Covered | [Default/static/private interface methods](#q55) |
    | [Private Methods - Java 9+](/topics/core-java/concepts.md#private-methods-java-9) | Missing | Covered | [Default/static/private interface methods](#q55) |
    | [Abstract Class](/topics/core-java/concepts.md#abstract-class) | Covered | Covered | [What is the difference between an `interface` and an `abstract class` in Java? When would you choose one over the other?](#what-is-the-difference-between-an-interface-and-an-abstract-class-in-java-when-would-you-choose-one-over-the-other) |
    | [Exceptions and resources](/topics/core-java/concepts.md#exceptions-and-resources) | Covered | Covered | [What happens if both the body and `close()` throw?](#what-happens-if-both-the-body-and-close-throw) |
    | [Checked Exceptions](/topics/core-java/concepts.md#checked-exceptions) | Covered | Covered | [Checked versus unchecked exceptions?](#checked-versus-unchecked-exceptions) |
    | [Unchecked Exceptions](/topics/core-java/concepts.md#unchecked-exceptions) | Covered | Covered | [Checked versus unchecked exceptions?](#checked-versus-unchecked-exceptions) |
    | [Catching Specific Exceptions](/topics/core-java/concepts.md#catching-specific-exceptions) | Partial | Covered | [Exception translation and secure boundaries](#q66) |
    | [Never Silently Swallow Exceptions](/topics/core-java/concepts.md#never-silently-swallow-exceptions) | Partial | Covered | [Exception translation and secure boundaries](#q66) |
    | [Preserve the original cause](/topics/core-java/concepts.md#preserve-the-original-cause) | Partial | Covered | [Exception translation and secure boundaries](#q66) |
    | [Handle exceptions at the appropriate layer](/topics/core-java/concepts.md#handle-exceptions-at-the-appropriate-layer) | Partial | Covered | [Exception translation and secure boundaries](#q66) |
    | [Log once at the appropriate boundary](/topics/core-java/concepts.md#log-once-at-the-appropriate-boundary) | Partial | Covered | [Exception translation and secure boundaries](#q66) |
    | [Use try-with-resources for resource cleanup](/topics/core-java/concepts.md#use-try-with-resources-for-resource-cleanup) | Covered | Covered | [What happens if both the body and `close()` throw?](#what-happens-if-both-the-body-and-close-throw) |
    | [Handle `InterruptedException` correctly](/topics/core-java/concepts.md#handle-interruptedexception-correctly) | Covered | Covered | [A worker catches InterruptedException, logs it, and continues. How would you preserve cancellation?](#a-worker-catches-interruptedexception-logs-it-and-continues-how-would-you-preserve-cancellation) |
    | [Don't use exceptions for normal control flow](/topics/core-java/concepts.md#dont-use-exceptions-for-normal-control-flow) | Partial | Covered | [Exception translation and secure boundaries](#q66) |
    | [Avoid exposing sensitive information](/topics/core-java/concepts.md#avoid-exposing-sensitive-information) | Partial | Covered | [Exception translation and secure boundaries](#q66) |
    | [Never Leak Details to the End User or Client](/topics/core-java/concepts.md#never-leak-details-to-the-end-user-or-client) | Partial | Covered | [Exception translation and secure boundaries](#q66) |
    | [Sanitize Server Logs (Prevent Log Injection & PII Leaks)](/topics/core-java/concepts.md#sanitize-server-logs-prevent-log-injection-pii-leaks) | Partial | Covered | [Exception translation and secure boundaries](#q66) |
    | [Mask Stack Traces in Production](/topics/core-java/concepts.md#mask-stack-traces-in-production) | Partial | Covered | [Exception translation and secure boundaries](#q66) |
    | [Common Java Errors](/topics/core-java/concepts.md#common-java-errors) | Missing | Covered | [Initialization failures and Error diagnosis](#q67) |
    | [OutOfMemoryError](/topics/core-java/concepts.md#outofmemoryerror) | Missing | Covered | [Initialization failures and Error diagnosis](#q67) |
    | [StackOverflowError](/topics/core-java/concepts.md#stackoverflowerror) | Missing | Covered | [Initialization failures and Error diagnosis](#q67) |
    | [NoClassDefFoundError](/topics/core-java/concepts.md#noclassdeffounderror) | Missing | Covered | [Initialization failures and Error diagnosis](#q67) |
    | [What should/shouldn't catch exceptions](/topics/core-java/concepts.md#what-shouldshouldnt-catch-exceptions) | Missing | Covered | [Initialization failures and Error diagnosis](#q67) |
    | [Try-with-resources translation](/topics/core-java/concepts.md#try-with-resources-translation) | Covered | Covered | [What happens if both the body and `close()` throw?](#what-happens-if-both-the-body-and-close-throw) |
    | [Optional](/topics/core-java/concepts.md#optional) | Partial | Covered | [Optional composition](#q72) |
    | [Collections](/topics/core-java/concepts.md#collections) | Covered | Covered | [List, Set or Map?](#list-set-or-map) |
    | [Removing while iterating](/topics/core-java/concepts.md#removing-while-iterating) | Covered | Covered | [Why can removal during for-each iteration fail?](#why-can-removal-during-for-each-iteration-fail) |
    | [List](/topics/core-java/concepts.md#list) | Covered | Covered | [List, Set or Map?](#list-set-or-map) |
    | [ArrayList internals](/topics/core-java/concepts.md#arraylist-internals) | Covered | Covered | [What happens when ArrayList grows or inserts in the middle?](#what-happens-when-arraylist-grows-or-inserts-in-the-middle) |
    | [ArrayList growth and iteration](/topics/core-java/concepts.md#arraylist-growth-and-iteration) | Covered | Covered | [What happens when ArrayList grows or inserts in the middle?](#what-happens-when-arraylist-grows-or-inserts-in-the-middle) |
    | [LinkedList internals](/topics/core-java/concepts.md#linkedlist-internals) | Covered | Covered | [Why does `ArrayList` usually outperform `LinkedList`?](#why-does-arraylist-usually-outperform-linkedlist) |
    | [ArrayList vs LinkedList performance](/topics/core-java/concepts.md#arraylist-vs-linkedlist-performance) | Covered | Covered | [What happens when ArrayList grows or inserts in the middle?](#what-happens-when-arraylist-grows-or-inserts-in-the-middle) |
    | [sublist()](/topics/core-java/concepts.md#sublist) | Partial | Covered | [Backed range ownership](#q58) |
    | [Mutable vs immutable vs unmodifiable lists](/topics/core-java/concepts.md#mutable-vs-immutable-vs-unmodifiable-lists) | Partial | Covered | [Factory, snapshot, and view contracts](#q59) |
    | [Choosing the right List](/topics/core-java/concepts.md#choosing-the-right-list) | Covered | Covered | [Why does `ArrayList` usually outperform `LinkedList`?](#why-does-arraylist-usually-outperform-linkedlist) |
    | [Set](/topics/core-java/concepts.md#set) | Partial | Covered | [Sorted identity and range navigation](#q60) |
    | [TreeSet: Comparable vs Comparator](/topics/core-java/concepts.md#treeset-comparable-vs-comparator) | Partial | Covered | [Sorted identity and range navigation](#q60) |
    | [Practical use cases](/topics/core-java/concepts.md#practical-use-cases) | Partial | Covered | [Sorted identity and range navigation](#q60) |
    | [Map](/topics/core-java/concepts.md#map) | Covered | Covered | [List, Set or Map?](#list-set-or-map) |
    | [HashMap internals](/topics/core-java/concepts.md#hashmap-internals) | Covered | Covered | [How does HashMap find a key?](#how-does-hashmap-find-a-key) |
    | [How put() works conceptually](/topics/core-java/concepts.md#how-put-works-conceptually) | Covered | Covered | [How does HashMap find a key?](#how-does-hashmap-find-a-key) |
    | [How get() works conceptually](/topics/core-java/concepts.md#how-get-works-conceptually) | Covered | Covered | [How does HashMap find a key?](#how-does-hashmap-find-a-key) |
    | [HashMap lookup](/topics/core-java/concepts.md#hashmap-lookup) | Covered | Covered | [How does HashMap find a key?](#how-does-hashmap-find-a-key) |
    | [LinkedHashMap internals](/topics/core-java/concepts.md#linkedhashmap-internals) | Covered | Covered | [How can get change a LinkedHashMap, and why does that matter for an LRU cache?](#how-can-get-change-a-linkedhashmap-and-why-does-that-matter-for-an-lru-cache) |
    | [TreeMap internals](/topics/core-java/concepts.md#treemap-internals) | Partial | Covered | [Sorted identity and range navigation](#q60) |
    | [Thread-Safe Collections and ConcurrentHashMap Internals](/topics/core-java/concepts.md#thread-safe-collections-and-concurrenthashmap-internals) | Partial | Covered | [Collection choice and bounded admission](#q63) |
    | [ConcurrentHashMap internals](/topics/core-java/concepts.md#concurrenthashmap-internals) | Partial | Covered | [Atomic mapping updates](#q62) |
    | [CAS(Compare-and-swap) vs synchronized](/topics/core-java/concepts.md#cascompare-and-swap-vs-synchronized) | Partial | Covered | [CAS versus compound locking](#q65) |
    | [Atomic operations: compute, merge, putIfAbsent](/topics/core-java/concepts.md#atomic-operations-compute-merge-putifabsent) | Partial | Covered | [Atomic mapping updates](#q62) |
    | [Sequenced collections (Java 21)](/topics/core-java/concepts.md#sequenced-collections-java-21) | Covered | Covered | [What contract do Sequenced Collections introduce and how do their reverse-order views work?](#what-contract-do-sequenced-collections-introduce-and-how-do-their-reverse-order-views-work) |
    | [Fail-fast and weakly-consistent iterators](/topics/core-java/concepts.md#fail-fast-and-weakly-consistent-iterators) | Partial | Covered | [Iterator consistency contracts](#q61) |
    | [Generics and PECS](/topics/core-java/concepts.md#generics-and-pecs) | Covered | Covered | [What do `? extends T` and `? super T` mean?](#what-do-extends-t-and-super-t-mean) |
    | [Common naming conventions](/topics/core-java/concepts.md#common-naming-conventions) | Partial | Covered | [Bounds, invariance, and arrays](#q56) |
    | [Bounded type parameters](/topics/core-java/concepts.md#bounded-type-parameters) | Partial | Covered | [Bounds, invariance, and arrays](#q56) |
    | [Generic types are invariant](/topics/core-java/concepts.md#generic-types-are-invariant) | Partial | Covered | [Bounds, invariance, and arrays](#q56) |
    | [Wildcards and PECS](/topics/core-java/concepts.md#wildcards-and-pecs) | Covered | Covered | [What do `? extends T` and `? super T` mean?](#what-do-extends-t-and-super-t-mean) |
    | [? extends T — Upper-bounded wildcard](/topics/core-java/concepts.md#extends-t-upper-bounded-wildcard) | Covered | Covered | [What do `? extends T` and `? super T` mean?](#what-do-extends-t-and-super-t-mean) |
    | [? super T — Lower-bounded wildcard](/topics/core-java/concepts.md#super-t-lower-bounded-wildcard) | Covered | Covered | [What do `? extends T` and `? super T` mean?](#what-do-extends-t-and-super-t-mean) |
    | [PECS — Producer Extends, Consumer Super](/topics/core-java/concepts.md#pecs-producer-extends-consumer-super) | Covered | Covered | [What do `? extends T` and `? super T` mean?](#what-do-extends-t-and-super-t-mean) |
    | [Unbounded wildcard `<?>`](/topics/core-java/concepts.md#unbounded-wildcard) | Covered | Covered | [Is `List<?>` the same as `List<Object>`, and what can you safely add?](#is-list-the-same-as-list-and-what-can-you-safely-add) |
    | [`List<?>` vs ListObject](/topics/core-java/concepts.md#list-vs-listobject) | Covered | Covered | [Is `List<?>` the same as `List<Object>`, and what can you safely add?](#is-list-the-same-as-list-and-what-can-you-safely-add) |
    | [Type Erasure](/topics/core-java/concepts.md#type-erasure) | Covered | Covered | [What does type erasure remove?](#what-does-type-erasure-remove) |
    | [Restrictions caused by type erasure](/topics/core-java/concepts.md#restrictions-caused-by-type-erasure) | Missing | Covered | [Erased construction and heap pollution](#q57) |
    | [Bridge methods](/topics/core-java/concepts.md#bridge-methods) | Covered | Covered | [Why can reflection find two get methods when a generic subclass declares only one?](#why-can-reflection-find-two-get-methods-when-a-generic-subclass-declares-only-one) |
    | [JMM and Concurrency Fundamentals](/topics/core-java/concepts.md#jmm-and-concurrency-fundamentals) | Partial | Covered | [Happens-before and publication](#q64) |
    | [Java Memory Model (JMM)](/topics/core-java/concepts.md#java-memory-model-jmm) | Partial | Covered | [Happens-before and publication](#q64) |
    | [Heap vs Stack](/topics/core-java/concepts.md#heap-vs-stack) | Partial | Covered | [Happens-before and publication](#q64) |
    | [Stack](/topics/core-java/concepts.md#stack) | Partial | Covered | [Happens-before and publication](#q64) |
    | [Heap](/topics/core-java/concepts.md#heap) | Partial | Covered | [Happens-before and publication](#q64) |
    | [What is thread visibility?](/topics/core-java/concepts.md#what-is-thread-visibility) | Partial | Covered | [Happens-before and publication](#q64) |
    | [What is volatile?](/topics/core-java/concepts.md#what-is-volatile) | Partial | Covered | [Happens-before and publication](#q64) |
    | [What is synchronized?](/topics/core-java/concepts.md#what-is-synchronized) | Partial | Covered | [Multi-field invariants and monitor ownership](#q65) |
    | [How synchronized works](/topics/core-java/concepts.md#how-synchronized-works) | Partial | Covered | [Multi-field invariants and monitor ownership](#q65) |
    | [Synchronized method vs synchronized block](/topics/core-java/concepts.md#synchronized-method-vs-synchronized-block) | Partial | Covered | [Multi-field invariants and monitor ownership](#q65) |
    | [What is happens-before?](/topics/core-java/concepts.md#what-is-happens-before) | Partial | Covered | [Happens-before and publication](#q64) |
    | [Memory barriers and instruction reordering](/topics/core-java/concepts.md#memory-barriers-and-instruction-reordering) | Partial | Covered | [Happens-before and publication](#q64) |
    | [Atomic variables](/topics/core-java/concepts.md#atomic-variables) | Partial | Covered | [Multi-field invariants and monitor ownership](#q65) |
    | [volatile vs synchronized vs AtomicInteger](/topics/core-java/concepts.md#volatile-vs-synchronized-vs-atomicinteger) | Partial | Covered | [Multi-field invariants and monitor ownership](#q65) |
    | [Advanced example: correct bank transfer](/topics/core-java/concepts.md#advanced-example-correct-bank-transfer) | Partial | Covered | [Multi-field invariants and monitor ownership](#q65) |
    | [Streams](/topics/core-java/concepts.md#streams) | Covered | Covered | [Intermediate versus terminal stream operation?](#intermediate-versus-terminal-stream-operation) |
    | [Creating streams](/topics/core-java/concepts.md#creating-streams) | Partial | Covered | [Sources, prefixes, and termination](#q68) |
    | [Intermediate vs terminal operations](/topics/core-java/concepts.md#intermediate-vs-terminal-operations) | Covered | Covered | [Intermediate versus terminal stream operation?](#intermediate-versus-terminal-stream-operation) |
    | [Short-circuiting](/topics/core-java/concepts.md#short-circuiting) | Partial | Covered | [Sources, prefixes, and termination](#q68) |
    | [Collectors](/topics/core-java/concepts.md#collectors) | Partial | Covered | [Reduction and collector laws](#q69) |
    | [Encounter order](/topics/core-java/concepts.md#encounter-order) | Partial | Covered | [Ordering and primitive pipelines](#q70) |
    | [Java 9+ additions worth knowing](/topics/core-java/concepts.md#java-9-additions-worth-knowing) | Partial | Covered | [Sources, prefixes, and termination](#q68) |
    | [reduce vs collect](/topics/core-java/concepts.md#reduce-vs-collect) | Partial | Covered | [Reduction and collector laws](#q69) |
    | [Primitive streams](/topics/core-java/concepts.md#primitive-streams) | Partial | Covered | [Ordering and primitive pipelines](#q70) |
    | [Side effects and non-interference](/topics/core-java/concepts.md#side-effects-and-non-interference) | Covered | Covered | [A parallel stream calls a pricing API and throughput collapses. Redesign it.](#a-parallel-stream-calls-a-pricing-api-and-throughput-collapses-redesign-it) |
    | [Exceptions in stream pipelines](/topics/core-java/concepts.md#exceptions-in-stream-pipelines) | Partial | Covered | [Explicit per-item failure policy](#q71) |
    | [Checked exceptions in lambdas](/topics/core-java/concepts.md#checked-exceptions-in-lambdas) | Partial | Covered | [Explicit per-item failure policy](#q71) |
    | [The throwing-functional-interface adapter](/topics/core-java/concepts.md#the-throwing-functional-interface-adapter) | Partial | Covered | [Explicit per-item failure policy](#q71) |
    | [The full option space](/topics/core-java/concepts.md#the-full-option-space) | Partial | Covered | [Explicit per-item failure policy](#q71) |
    | [Failing one element without failing the pipeline](/topics/core-java/concepts.md#failing-one-element-without-failing-the-pipeline) | Partial | Covered | [Explicit per-item failure policy](#q71) |
    | [Skipping failed elements](/topics/core-java/concepts.md#skipping-failed-elements) | Partial | Covered | [Explicit per-item failure policy](#q71) |
    | [Catching around the terminal](/topics/core-java/concepts.md#catching-around-the-terminal) | Partial | Covered | [Explicit per-item failure policy](#q71) |
    | [Sneaky throws and other traps](/topics/core-java/concepts.md#sneaky-throws-and-other-traps) | Partial | Covered | [Explicit per-item failure policy](#q71) |
    | [Closing streams](/topics/core-java/concepts.md#closing-streams) | Covered | Covered | [Why must a stream returned by Files.lines be closed when a list stream usually need not be?](#why-must-a-stream-returned-by-fileslines-be-closed-when-a-list-stream-usually-need-not-be) |
    | [Parallel streams](/topics/core-java/concepts.md#parallel-streams) | Covered | Covered | [A parallel stream calls a pricing API and throughput collapses. Redesign it.](#a-parallel-stream-calls-a-pricing-api-and-throughput-collapses-redesign-it) |
    | [Stream execution](/topics/core-java/concepts.md#stream-execution) | Covered | Covered | [When does a stream execute, and when is a loop the better choice?](#when-does-a-stream-execute-and-when-is-a-loop-the-better-choice) |

String representation also has a dedicated [Unicode unit question](#q50). For calendar versus
elapsed time and DST ambiguity, see the existing [scheduling scenario](#a-daily-0230-job-skips-a-run-in-march-and-runs-twice-in-october-what-would-you-investigate).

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
    component-based equality like DTOs, API payloads, or composite map keys. They are shallowly, not deeply, immutable. [Concept](/topics/core-java/concepts.md#immutability-and-java-21-data-types)

    Before records, if I just wanted a class to hold a couple of fields, I had to write - or reply on Lombok or my IDE to generate constructor, getters, setters, equals(), and hashCode() methods. Not only did that clutter the codebase, it wwas also error-prone. If someone added a new field later and forgot to update equals() or hashCode(), it introduced bugs.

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

    - List is an ordered sequence that allows duplicates and supports positional access.
    - Set is collection of unique elements (no duplicates by `equals/hashCode`), optimized for membership checks.
    - Map is a key-value lookup table where keys are unique and values can be duplicated
    [Concept](/topics/core-java/concepts.md#collections)

    ??? example "Example"

        ```java
        --8<-- "modules/01-core-java/src/examples/java/lab/corejava/questions/Q06CollectionsHierarchyExample.java"
        ```

### Intermediate versus terminal stream operation?

??? question "Reveal answer"

    - Intermediate operations build a lazy pipeline; they transform or filter a stream and return a new Stream.
    - Terminal operations consume the stream to produce a concrete result or side effect. They trigger execution of the entire pipeline and close the stream. [Concept](/topics/core-java/concepts.md#streams)

    ??? example "Example"

        ```java
        --8<-- "modules/01-core-java/src/examples/java/lab/corejava/questions/Q08StreamLazinessExample.java"
        ```

### What do `? extends T` and `? super T` mean?

??? question "Reveal answer"

    - `extends` safely reads values as T from a producer;
    - `super` safely writes T into a consumer PECS.

    Key to remember:

    - ? extends Number: don't know exactly what type it is, but it's a subtype of Number, so we can read it as Number, but not sure to add anything to it.
    - ? super Integer: it is a supper type of `Integer`, so we can add `Integer` to it. However, we can not get elements as Integer.
    
    [Concept](/topics/core-java/concepts.md#generics-and-pecs)

    ??? example "Example"

        ```java
        --8<-- "modules/01-core-java/src/examples/java/lab/corejava/questions/Q07GenericsPecsExample.java"
        ```

### How do the JDK, JRE, and JVM differ when building and deploying Java?

??? question "Reveal answer"

    - JDK supplies development tools such as javac; the runtime supplies libraries.
    - JVM that executes bytecode. Modern deployments may use a full JDK or a custom runtime image rather than a separately installed JRE. Bytecode compatibility still depends on the target runtime version.

    [Concept](/topics/core-java/concepts.md#jdk-jre-and-jvm)

    ??? example "Example"

        ```java
        --8<-- "modules/01-core-java/src/examples/java/lab/corejava/questions/Q31RuntimeTooling.java"
        ```

### Why can a method mutate a supplied object but not replace the caller's reference?

??? question "Reveal answer"

    Java copies every argument value, including reference values. Caller and callee initially refer to the same object, so mutation is visible. Assigning a different object to the parameter changes only the callee's local copy.

    [Concept](/topics/core-java/concepts.md#pass-by-value-the-interview-trap-that-never-dies)

    ??? example "Example"

        ```java
        --8<-- "modules/01-core-java/src/examples/java/lab/corejava/questions/Q32PassByValue.java"
        ```

### Does a static method dispatch like an overridden instance method?

??? question "Reveal answer"

    No. Static methods are hidden and selected from the compile-time type; overridden instance methods dispatch on the runtime object. Prefer class-qualified static calls to make this distinction visible.

    [Concept](/topics/core-java/concepts.md#static-belonging-to-the-class-not-the-instance)

    ??? example "Example"

        ```java
        --8<-- "modules/01-core-java/src/examples/java/lab/corejava/questions/Q33StaticDispatch.java"
        ```

### Does var mean dynamic typing, and what does `new ArrayList<>()` infer with var?

??? question "Reveal answer"

    var performs compile-time local type inference, not dynamic typing. With no target element type, var values = `new ArrayList<>()` infers `ArrayList<Object>`; values can therefore contain unrelated types. Supply a type argument or an explicit interface type when the element contract matters.

    [Concept](/topics/core-java/concepts.md#var-local-type-inference)

    ??? example "Example"

        ```java
        --8<-- "modules/01-core-java/src/examples/java/lab/corejava/questions/Q34VarInference.java"
        ```

<!-- --8<-- [end:basic] -->

<!-- --8<-- [start:intermediate] -->

## Intermediate

### How does HashMap find a key?

??? question "Reveal answer"

    It spreads `hashCode`, masks to a bucket, then checks hash and equality.

    **Internal Mechanism:** Buckets hold nodes as lists or trees; resize changes the mask and redistributes nodes. The condition to treeify is that the bucket size must be at least 8 and the table size must be at least 64.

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

    Mutation can change its lookup bucket while the node remains in the insertion bucket.

    **Internal Mechanism:** HashMap never watches or re-indexes key state.

    **Common Mistake:** Replacing HashMap with ConcurrentHashMap; concurrency does not stabilize identity.
    [Review](/topics/core-java/code-review.md#mutable-map-key) · [Solution](/topics/core-java/solutions.md#immutable-map-identity)

    ??? example "Example"

        ```java
        --8<-- "modules/01-core-java/src/examples/java/lab/corejava/questions/Q11ComparableVsComparatorExample.java"
        ```

### What happens when ArrayList grows or inserts in the middle?

??? question "Reveal answer"

    Append is amortized O(1); growth copies O(n), and middle insertion shifts a suffix.

    **Internal Mechanism:** Elements are references in a contiguous array.

    **Common Mistake:** Choosing LinkedList for indexed or cache-sensitive workloads without measuring.
    [Internals](/topics/core-java/concepts.md#arraylist-growth-and-iteration)

    ??? example "Example"

        ```java
        --8<-- "modules/01-core-java/src/examples/java/lab/corejava/questions/Q12ShallowVsDeepImmutabilityExample.java"
        ```

### Why should Comparator usually agree with equals?

??? question "Reveal answer"

    A comparator can use a different rule from `equals` when you are **just sorting a list**: both elements remain, even if they tie. But `TreeSet` also uses the comparator to detect duplicates. If two different objects compare as `0`, **only one remains in the TreeSet**. `TreeMap` has a similar consequence: they match the same key, so the second value replaces the first.

    **Start with the two rules:**

    - `equals` answers: "Do these objects represent the same value?" The class defines which fields matter.
    - A comparator answers: "Which comes first?" Returning `0` means they tie under that ordering.

    Imagine two products: **A has ID 101 and costs $25; B has ID 202 and also costs $25**. Their `equals` compares ID and price, so they are different. A price-only comparator returns `0` because their prices match.

    **Internal Mechanism:** `TreeSet` uses the comparator for **both ordering and duplicate detection**. When the second product compares as `0` against the stored product, the set treats it as already present and rejects the insertion. It does not use `equals` to break the tie. In contrast, sorting a list only changes order; it does not remove tied elements.

    The runnable example represents these products as `Product(id, priceCents)`, with **2500 cents** for each price:

    | Check or operation | Result | Why |
    |---|---|---|
    | `first.equals(second)` | `false` | Different IDs mean different record values. |
    | Price-only `compare(first, second)` | `0` | Both prices are 2500. |
    | Sort both in a `List` by price | Size **2** | Sorting keeps tied elements; it does not deduplicate. |
    | Add both to a `HashSet` | Size **2** | Membership uses `equals` and `hashCode`, not the price comparator. |
    | Add both to a price-ordered `TreeSet` | Size **1**; second `add` returns `false` | The comparator declares them equivalent. |
    | Ask that `TreeSet` whether it contains `second` | `true` | Membership uses the same comparison, even though the second insertion was rejected. |
    | Put both into a price-ordered `TreeMap` | One key mapping; the second value replaces the first | Comparison returning zero identifies the existing key. |

    **Fix:** Compare price, then ID. For **this two-component record**, comparison now returns zero exactly when both equality components match. A tie-breaker is not magic: if equality included additional fields, or used ID alone, the comparator would need to reflect that policy too. Keep all comparison/equality fields stable while an object is stored in a sorted collection.

    **Why "usually"?** A comparator is allowed to be inconsistent with `equals`, but a sorted set or map using it then fails to obey the general equality-based `Set` or `Map` contract. Deliberate case-insensitive or numeric equivalence needs clear documentation. A price-only comparator is perfectly useful for **sorting a list**, where tied elements remain in the list; sorting does not deduplicate them.

    **Common Mistake:** Thinking comparison returning zero only means "display these side by side." In a sorted set/map it also defines membership/key identity. In the opposite mismatch—equal values comparing nonzero—a tree can retain entries that an equality-based collection would consider duplicates.

    **Interview answer to remember:** "I can use a price-only comparator to sort a list, and both equally priced products stay in it. But TreeSet also uses that comparator to detect duplicates, so it keeps only one. TreeMap similarly treats them as the same key. For those collections, I usually make comparison returning zero mean the same thing as equals."

    [Concept and worked explanation](/topics/core-java/concepts.md#comparator-consistency-with-equals) · [Related sorted-identity question](#q60)

    ??? example "Example"

        ```java
        --8<-- "modules/01-core-java/src/examples/java/lab/corejava/questions/Q13ComparatorEqualityExample.java"
        ```

### What does type erasure remove?

??? question "Reveal answer"

    Most runtime type arguments are replaced by bounds; casts and bridge methods preserve source semantics.

    **Internal Mechanism:** Generic signatures may remain as metadata, but objects are not generally reified.

    **Common Mistake:** Expecting `instanceof List<String>` or `new T()`. [Internals](/topics/core-java/concepts.md#type-erasure)

    ??? example "Example"

        ```java
        --8<-- "modules/01-core-java/src/examples/java/lab/corejava/questions/Q14TypeErasureExample.java"
        ```

### How do lazy and stateful stream operations differ?

??? question "Reveal answer"

    Laziness delays traversal; stateful operations such as `sorted` may buffer before emitting.

    **Internal Mechanism:** The terminal operation drives a sink chain; stateful stages form barriers.

    **Common Mistake:** Assuming each stage first creates a full collection. [Internals](/topics/core-java/concepts.md#stream-execution)

    ??? example "Example"

        ```java
        --8<-- "modules/01-core-java/src/examples/java/lab/corejava/questions/Q15StatefulStreamOperationsExample.java"
        ```

### What happens if both the body and `close()` throw?

??? question "Reveal answer"

    The body exception remains primary and close failures are suppressed.

    **Internal Mechanism:** Compiler-generated nested close logic calls `addSuppressed` in reverse resource order.

    **Common Mistake:** Manual finally blocks that replace the original failure. [Internals](/topics/core-java/concepts.md#try-with-resources-translation)

    ??? example "Example"

        ```java
        --8<-- "modules/01-core-java/src/examples/java/lab/corejava/questions/Q16SuppressedExceptionsExample.java"
        ```

### How do pattern matching for switch and record patterns enhance type safety and exhaustiveness?

??? question "Reveal answer"

    Pattern matching lets a branch **check the type and bind its values together**, instead of assuming a subtype and casting manually. With a sealed hierarchy, an exhaustive switch also makes a missing subtype a **compilation error**. Record patterns extract the matched record's components; they do not provide exhaustiveness by themselves.

    **1. Unsafe explicit casting — the mistake appears at runtime.** A variable declared as `PaymentMethod` might contain a `CreditCard`, `BankTransfer`, or `Crypto`. Casting it to `CreditCard` compiles because that subtype is possible, but if the actual object is a bank transfer, Java throws `ClassCastException`. The compiler has not proved your assumption. The example below performs that cast, catches the expected failure, and asserts that it happened.

    **2. Pattern matching — access values only after the type matches.** In the example's switch, the bank-transfer record pattern matches a `BankTransfer` and binds its `iban`. A card branch binds the card number and limit only when the object is a `CreditCard`. You no longer write the unchecked assumption yourself. An explicit cast after a correct `instanceof` check can also be safe; patterns make that check-and-access relationship part of the syntax.

    **3. Exhaustiveness — a missing type is caught before the program runs.** The sealed `PaymentMethod` lists exactly three permitted direct subtypes. The switch handles all three and deliberately has no `default`.

    | Change to the example | Compiler result | What it teaches |
    |---|---|---|
    | Keep `CreditCard`, `BankTransfer`, and `Crypto`, with all three handled | Compiles | Every permitted subtype is covered. |
    | Add a fourth subtype, `GiftCard`, to `permits` and declare its record, but leave the switch unchanged | **Compilation error:** `the switch expression does not cover all possible input values` | The compiler forces you to decide how to handle the new subtype. |
    | Add a matching `GiftCard` branch too | Compiles again | The new case has been considered explicitly. |
    | Instead add a catch-all `default` | Compiles, even without a dedicated `GiftCard` branch | The fallback covers new subtypes, so missing business handling is no longer a compile-time error. |

    **Internal Mechanism:** Sealing tells the compiler which subtypes to check. Type and record patterns determine which values each branch covers. A guarded card branch for limits above 10,000 does **not** cover all cards, so the example also has an unguarded card branch. Likewise, verified crypto needs an unguarded fallback for unverified crypto. The explicit `case null` defines the null behavior; covering all non-null subtypes alone does not prevent a null input from throwing `NullPointerException`.

    **Common Mistake:** Saying this is merely a compiler warning, or assuming record deconstruction validates business rules. Missing coverage in this switch expression is a **compile error**; validation and guards still need deliberate design. Recompile consumers after changing a sealed hierarchy—source-level exhaustiveness checking is not automatic migration of already compiled code.

    [Pattern matching concepts](/topics/core-java/concepts.md#pattern-matching) · [Sealed types](/topics/core-java/concepts.md#sealed-types)

    ??? example "Example"

        ```java
        --8<-- "modules/01-core-java/src/examples/java/lab/corejava/questions/Q24PatternMatchingSwitchExample.java"
        ```

### What contract do Sequenced Collections introduce and how do their reverse-order views work?

??? question "Reveal answer"

    **Short Answer:** Java 21 gives collections with a **defined encounter order** a shared way to access both ends and obtain a reverse-order view. `SequencedCollection` covers collections such as lists/deques; `SequencedSet` adds set uniqueness; `SequencedMap` provides the corresponding map operations. Defined order does not necessarily mean sorted order.

    **Internal Mechanism:** `reversed()` returns a **live view of the same backing data**, not an independent copy. If the original list is `[a, b, c]`, the reverse view reads `[c, b, a]`. Adding `z` at the front of that view puts `z` at the end of the original: `[a, b, c, z]`. Later changes to the original are also visible through the view. Supported map operations behave similarly with the ends exchanged.

    **Common Mistake:** Confusing three different operations: `list.reversed()` creates a live view; `List.copyOf(list.reversed())` creates an unmodifiable shallow snapshot; `Collections.reverse(list)` reverses the mutable list in place, not by allocating a full copy. A live view is not thread-safe by itself and does not make an unmodifiable collection mutable. Sorted types may reject positional insertion, such as `TreeSet.addFirst`, because their comparator determines the order.

    [Contract, step-by-step view walkthrough, and restrictions](/topics/core-java/concepts.md#sequenced-collections-java-21)

    ??? example "Example"

        ```java
        --8<-- "modules/01-core-java/src/examples/java/lab/corejava/questions/Q25SequencedCollectionsExample.java"
        ```

### Can final or finally replace deterministic resource ownership?

??? question "Reveal answer"

    **First, what does "deterministic resource ownership" mean?** It combines two questions:

    - **Ownership — who must close it?** A file, socket, or database connection needs cleanup. The owner is the code responsible for closing or releasing it. If your method opens a file, it usually owns that file. If it receives a stream from its caller, the caller may retain ownership; the API must say who closes it.
    - **Deterministic cleanup — when does it close?** Cleanup happens at a defined point in the program, such as when a reading block finishes, whether it succeeds or throws. You do not wait for garbage collection to possibly reclaim the resource later.

    In plain language: **"We know who must close the resource, and at which point they must close it."**

    `final` does not close a resource; it only prevents reassignment of the variable. `finally` **can perform deterministic cleanup** when you explicitly call `close()` there. Try-with-resources is usually safer and clearer for owned `AutoCloseable` resources. Neither construct decides ownership for you: that is part of the API's contract.

    | Feature | What happens to an open resource? |
    |---|---|
    | Declare its variable `final` | It stays open until someone closes it. Preventing reassignment is not cleanup. |
    | Call `close()` in `finally` | You implement cleanup manually, including the necessary handling of initialization and close failures. |
    | Use try-with-resources | Java automatically calls `close()` when the block exits, including on an exception or return. |

    **Internal Mechanism:** Try-with-resources generates cleanup paths and closes successfully initialized resources in reverse order. If the body throws and closing also throws, the body exception remains primary and the close failure is suppressed. For example, a method that opens a file reader can own it within a try-with-resources block; the reader is closed when that block finishes. Closing a pooled connection usually returns it to the pool rather than destroying the physical connection.

    **Common Mistake:** Treating a `final` reference as automatic cleanup, closing a caller-owned resource without agreement, or assuming cleanup must survive an OS kill, `Runtime.halt`, or power failure. "Deterministic" means a defined cleanup point during normal program execution and exception handling—not a guarantee after abrupt process termination. Do not rely on finalization for timely cleanup.

    **Interview answer to remember:** "The owner is responsible for closing a resource at a defined point. `final` only prevents reassignment. I can close manually in `finally`, but I usually prefer try-with-resources because it handles cleanup and exception preservation for me."

    [Concept](/topics/core-java/concepts.md#final-finally-and-finalize)

    ??? example "Example"

        ```java
        --8<-- "modules/01-core-java/src/examples/java/lab/corejava/questions/Q35CleanupBoundaries.java"
        ```

    [Review resource ownership](/topics/core-java/code-review.md#resource-and-collection-mutation) · [Correct design](/topics/core-java/solutions.md#resource-safe-csv-processing)

### Why can reflection find two get methods when a generic subclass declares only one?

??? question "Reveal answer"

    The compiler can generate a synthetic bridge to preserve overriding after erasure. A subclass returning String may have both get():String and a bridge get():Object.

    **Internal Mechanism:** The erased parent signature returns Object. The generated bridge delegates to the specialized implementation so calls through the generic parent remain polymorphic. Reflection exposes isBridge and isSynthetic.

    **Common Mistake:** Treating every reflected method as an independently authored endpoint or callback.

    [Concept](/topics/core-java/concepts.md#bridge-methods)

    ??? example "Example"

        ```java
        --8<-- "modules/01-core-java/src/examples/java/lab/corejava/questions/Q36BridgeMethods.java"
        ```

### Is `List<?>` the same as `List<Object>`, and what can you safely add? { #is-list-the-same-as-list-and-what-can-you-safely-add }

??? question "Reveal answer"

    No. `List<?>` means a list of an unknown element type, whereas `List<Object>` explicitly accepts Object values. You can read Object values from `List<?>` but cannot add an arbitrary non-null value.

    **Internal Mechanism:** Invariance prevents assigning `List<String>` to `List<Object>`. A wildcard captures one unknown type; the compiler cannot prove that a supplied String or Integer matches it. Null is type-compatible, but a particular list may still reject mutation or null.

    **Common Mistake:** Calling `List<?>` an immutable list: existing elements can still be removed when its implementation permits removal.

    [Concept](/topics/core-java/concepts.md#unbounded-wildcard)

    ??? example "Example"

        ```java
        --8<-- "modules/01-core-java/src/examples/java/lab/corejava/questions/Q37WildcardCapture.java"
        ```

### How can get change a LinkedHashMap, and why does that matter for an LRU cache?

??? question "Reveal answer"

    An access-ordered LinkedHashMap moves an accessed entry toward the most-recent end. Insertion order is the default; access order is an explicit constructor option. Neither mode makes the map thread-safe.

    **Internal Mechanism:** The hash table locates an entry and the linked ordering structure tracks encounter order. In access-order mode, a successful get can structurally change iteration order; eviction can inspect the eldest entry.

    **Common Mistake:** Assuming get is read-only for synchronization or iterating while other code changes access order.

    [Concept](/topics/core-java/concepts.md#linkedhashmap-internals)

    ??? example "Example"

        ```java
        --8<-- "modules/01-core-java/src/examples/java/lab/corejava/questions/Q38AccessOrder.java"
        ```

### Why can orElse do unnecessary work when an Optional already contains a value?

??? question "Reveal answer"

    orElse evaluates its argument before the method call, while orElseGet invokes its supplier only for an empty Optional. Use the supplier form for expensive or effectful fallback work.

    **Internal Mechanism:** Java evaluates method arguments eagerly. Passing a lambda constructs a supplier but does not execute its body until Optional requests it. Exceptions or network calls in an eager fallback can occur even on a hit.

    **Common Mistake:** Assuming orElse is lazy merely because its result is not selected.

    [Concept](/topics/core-java/concepts.md#optional)

    ??? example "Example"

        ```java
        --8<-- "modules/01-core-java/src/examples/java/lab/corejava/questions/Q39OptionalFallback.java"
        ```

### Why must a stream returned by Files.lines be closed when a list stream usually need not be?

??? question "Reveal answer"

    The file stream owns an external resource (the file handle), while a collection stream does not.

    - File streaming must be closed to release the external resources; a terminal operation does not automatically close the stream.
    - A list stream generally has no external resource to release and is managed by the garbage collector.

    **Internal Mechanism:** Stream.close executes registered close handlers. try-with-resources invokes close even if traversal or parsing fails; API ownership must say whether a method consumes or returns the resource.

    **Common Mistake:** Assuming count, collect, or forEach closes an I/O-backed stream.

    [Concept](/topics/core-java/concepts.md#closing-streams)

    ??? example "Example"

        ```java
        --8<-- "modules/01-core-java/src/examples/java/lab/corejava/questions/Q40StreamOwnership.java"
        ```

    [Review resource ownership](/topics/core-java/code-review.md#resource-and-collection-mutation) · [Correct design](/topics/core-java/solutions.md#resource-safe-csv-processing)

### Why must equality work through Object references, and how can inheritance break symmetry? { #q46 }

??? question "Reveal answer"

    **Short Answer:** `equals` must be the override `boolean equals(Object)`, not an overload like `equals(Customer)` — callers and collections hold `Object`/`T` references, so the overload is never reached. With inheritance, pick one policy: `instanceof` breaks symmetry once a subclass adds equality state; `getClass()` keeps symmetry but rejects subclasses such as proxies.

    **Internal Mechanism:** The compiler selects the overload by the *compile-time* parameter type; only overriding dispatches on the receiver's runtime type. `HashMap`, `List.contains` and `Set.add` all call `equals(Object)`. With `instanceof`, `parent.equals(child)` can be `true` while `child.equals(parent)` is `false` because the parent's check ignores the child's extra field — `a.equals(b) != b.equals(a)`. `getClass()` compares exact runtime classes, which is symmetric but fails for JPA proxies, so entities use a stable identity field instead.

    **Common Mistake:** Writing `equals(Customer)` as an overload (with or without `@Override` failing to compile) and testing only same-concrete-type variables, or assuming two records with identical components but different record types are equal.

    [Concept](/topics/core-java/concepts.md#equality-dispatch)

    [Related review](/topics/core-java/code-review.md#mutable-map-key) · [Correct design](/topics/core-java/solutions.md#immutable-map-identity)

    ??? example "Example"

        ```java
        --8<-- "modules/01-core-java/src/examples/java/lab/corejava/questions/Q46EqualityDispatch.java"
        ```

### When should a domain use enums versus a sealed hierarchy, and what happens when variants change? { #q48 }

??? question "Reveal answer"

    **Short Answer:** Use enums for a fixed set of named instances; use sealed types for a closed family whose variants carry different state. Use an ordinary interface for independently extensible plugins.

    **Internal Mechanism:** EnumSet uses bit-based membership and EnumMap uses enum-oriented storage; EnumMap is not a bit vector. A sealed direct subtype must be final, sealed, or non-sealed. In a named module permitted subclasses share that module; in the unnamed module they share a package. Exhaustive switches without default expose new variants on recompilation.

    **Common Mistake:** Persisting ordinal as a durable identifier, assuming enum instances cannot contain mutable state, or assuming separately compiled old clients are automatically safe after a sealed hierarchy evolves.

    [Concept](/topics/core-java/concepts.md#choosing-enum-vs-sealed-vs-open-interface) · [Variant changes](/topics/core-java/concepts.md#what-happens-when-variants-change)

    ??? example "Example"

        ```java
        --8<-- "modules/01-core-java/src/examples/java/lab/corejava/questions/Q48ClosedDomains.java"
        ```

### What does String.intern guarantee, and should identity be used for ordinary text equality? { #q49 }

??? question "Reveal answer"

    **Short Answer:** intern returns the canonical pooled reference for equal string content. Ordinary text comparison should still use equals; equal values need not already be the same object.

    **Internal Mechanism:** Literal strings and constant expressions are interned. Runtime construction can produce equal but distinct objects. Immutability makes sharing and stable hashing possible, but the compact-string storage representation is an implementation detail, not a different equality contract.

    **Common Mistake:** Relying on identity because literal-only tests happen to pass, or interning unbounded request values without measuring memory and contention. Repeated local accumulation generally suits StringBuilder; simple + expressions may already be optimized.

    [Concept](/topics/core-java/concepts.md#string-representation-and-pool)

    ??? example "Example"

        ```java
        --8<-- "modules/01-core-java/src/examples/java/lab/corejava/questions/Q49StringCanonicalization.java"
        ```

### Why can a text length limit disagree with the number of visible characters or encoded bytes? { #q50 }

??? question "Reveal answer"

    **Short Answer:** String.length counts UTF-16 code units, not Unicode code points, grapheme clusters, or bytes. Choose the unit that the boundary actually constrains.

    **Internal Mechanism:** Supplementary code points occupy surrogate pairs. Even code-point counts differ from user-perceived characters when combining marks or joined emoji are present. UTF-8 byte length depends on encoding; Java compact strings do not change the public UTF-16 indexing contract.

    **Common Mistake:** Cutting arbitrary char indexes and splitting surrogate pairs, or using length to enforce a byte-limited database or wire field.

    [Concept](/topics/core-java/concepts.md#string-representation-and-pool)

    ??? example "Example"

        ```java
        --8<-- "modules/01-core-java/src/examples/java/lab/corejava/questions/Q50UnicodeUnits.java"
        ```

### What whitespace does a text block preserve, and does formatted make SQL parameters safe? { #q51 }

??? question "Reveal answer"

    **Short Answer:** Text blocks are String literals with incidental indentation processing; the closing delimiter influences indentation and the final newline. Formatting substitutes text, not bound SQL parameters.

    **Internal Mechanism:** Line terminators are normalized and incidental whitespace is removed before escape processing. A line-continuation escape can suppress a newline; explicit escapes can preserve intended spaces. The example keeps a parameter placeholder and checks the exact resulting string.

    **Common Mistake:** Interpolating user input with formatted and treating it like a prepared statement. Bind data through JDBC or the framework, and keep SQL structure separate from parameter values.

    [Concept](/topics/core-java/concepts.md#text-blocks-java-15)

    ??? example "Example"

        ```java
        --8<-- "modules/01-core-java/src/examples/java/lab/corejava/questions/Q51TextBlockWhitespace.java"
        ```

### When does static initialization run, and how do static nested classes differ from inner classes? { #q53 }

??? question "Reveal answer"

    **Short Answer:** Initialization happens on active use, once per initialized class in its defining loader, with static fields and blocks in textual order after superclass initialization. Reading an inlined compile-time constant need not initialize its declaring class.

    **Internal Mechanism:** Creating an instance, invoking a declared static method, or accessing a nonconstant static field can trigger initialization. A static nested class needs no enclosing instance; a non-static inner instance has an enclosing instance relationship that can retain its owner.

    **Common Mistake:** Treating static as global across all class loaders or inherently thread-safe. Static initialization publishes initial state safely; subsequent mutation still needs synchronization. A growing static cache can retain objects indefinitely.

    [Concept](/topics/core-java/concepts.md#static-belonging-to-the-class-not-the-instance)

    ??? example "Example"

        ```java
        --8<-- "modules/01-core-java/src/examples/java/lab/corejava/questions/Q53InitializationAndNesting.java"
        ```

### How would you choose time types and make time-dependent code deterministic in tests? { #q54 }

??? question "Reveal answer"

    **Short Answer:** Use Instant for timeline events, LocalDate for calendar dates, LocalDateTime for wall time without a zone, OffsetDateTime for a fixed offset, and ZonedDateTime for regional rules. Inject Clock rather than reading the host clock implicitly.

    **Internal Mechanism:** The same instant can fall on different local dates in different zones. A fixed offset does not encode future regional DST rules. Duration models elapsed time; Period models calendar units. DateTimeFormatter is immutable and thread-safe; use monotonic nanoTime differences for elapsed deadlines.

    **Common Mistake:** Assuming LocalDateTime is UTC or stores enough information to reconstruct an instant. A fixed Clock does not freeze code that still calls now without using it.

    [Concept](/topics/core-java/concepts.md#javatime-jsr-310)

    ??? example "Example"

        ```java
        --8<-- "modules/01-core-java/src/examples/java/lab/corejava/questions/Q54ClockAndTimeTypes.java"
        ```

### How does a class resolve conflicting default methods from two interfaces? { #q55 }

??? question "Reveal answer"

    **Short Answer:** A concrete class method wins over an interface default; a more-specific interface default wins over a less-specific one. Unrelated defaults with the same signature require an explicit override.

    **Internal Mechanism:** The override can delegate with InterfaceName.super.method for eligible direct superinterfaces. Interface static methods are called on the interface and are not inherited as instance methods; private interface methods share implementation internally without becoming part of the public contract.

    **Common Mistake:** Expecting interface declaration order to resolve conflicts, or assuming an interface can hold per-instance mutable state. An abstract class is the alternative when shared construction or instance state is required.

    [Concept](/topics/core-java/concepts.md#default-methods)

    ??? example "Example"

        ```java
        --8<-- "modules/01-core-java/src/examples/java/lab/corejava/questions/Q55DefaultMethods.java"
        ```

### Why are generic collections invariant while arrays allow covariance, and where do bounds fit? { #q56 }

??? question "Reveal answer"

    **Short Answer:** `List<Integer>` is not a subtype of `List<Number>`: otherwise a caller could insert a Double. Number[] can reference Integer[], but the runtime component type then rejects incompatible stores. Bounds express required capabilities; wildcards express allowed variance at a use site.

    **Internal Mechanism:** Arrays retain their runtime component type; generic instances generally erase element type arguments. A bound such as T extends `Comparable<? super T>` allows comparison supplied by a supertype. PECS permits producer reads and consumer writes without making the generic declaration covariant.

    **Common Mistake:** Confusing T extends Number with `List<Integer>` being assignable to `List<Number>`, or assuming a lower-bounded wildcard can be read as its bound rather than Object. T, E, K, and V are naming conventions, not special keywords.

    [Concept](/topics/core-java/concepts.md#generic-types-are-invariant)

    ??? example "Example"

        ```java
        --8<-- "modules/01-core-java/src/examples/java/lab/corejava/questions/Q56GenericBounds.java"
        ```

### Why can a generic factory not use new T or create `List<String>[]` directly? { #q57 }

??? question "Reveal answer"

    **Short Answer:** Erasure does not supply a concrete constructor or a reified `List<String>` array component. Pass a `Supplier<T>` for construction and prefer nested generic collections to arrays of parameterized types.

    **Internal Mechanism:** Erasure uses the leftmost bound or Object, with casts and sometimes bridges preserving source-level typing. `List<String>` and `List<Integer>` share a runtime class; declaration signatures can still retain metadata. instanceof `List<?>` is legal, but instanceof `List<String>` is not; overloads with identical erased signatures clash.

    **Common Mistake:** Using raw types or unchecked generic-array casts to bypass the restriction. They can cause heap pollution: a variable claims a parameterized type that its contents violate. SafeVarargs is a promise about implementation safety, not a runtime validator.

    [Concept](/topics/core-java/concepts.md#restrictions-caused-by-type-erasure)

    ??? example "Example"

        ```java
        --8<-- "modules/01-core-java/src/examples/java/lab/corejava/questions/Q57ErasedConstruction.java"
        ```

### Does subList own its elements, and when should a caller copy it? { #q58 }

??? question "Reveal answer"

    **Short Answer:** subList is a backed range view, not an independent collection. Changes through the view can change the original; copy it when ownership or lifetime should be independent.

    **Internal Mechanism:** set writes through to the parent and clear removes the selected range. Structural parent changes outside the view make subsequent view semantics undefined by the List contract; common implementations detect them with ConcurrentModificationException. A small retained view can also retain a much larger backing list.

    **Common Mistake:** Returning a view from a service as though it were a stable snapshot, or assuming List.copyOf also clones mutable element objects.

    [Concept](/topics/core-java/concepts.md#sublist)

    ??? example "Example"

        ```java
        --8<-- "modules/01-core-java/src/examples/java/lab/corejava/questions/Q58SubListOwnership.java"
        ```

### How do Arrays.asList, unmodifiableList, copyOf, and Stream.toList differ? { #q59 }

??? question "Reveal answer"

    **Short Answer:** Arrays.asList is fixed-size and array-backed; unmodifiableList is a read-only live view. copyOf makes an unmodifiable shallow snapshot and rejects nulls. Stream.toList returns an unmodifiable list and permits null elements.

    **Internal Mechanism:** Arrays.asList permits set but not size changes. View restrictions do not stop backing aliases from changing data. List.of rejects nulls; Collectors.toList does not promise a particular implementation or mutability. Use toCollection(ArrayList::new) for an explicit mutable result.

    **Common Mistake:** Equating unmodifiable with deeply immutable, or assuming every method named toList has the same contract.

    [Concept](/topics/core-java/concepts.md#mutable-vs-immutable-vs-unmodifiable-lists)

    ??? example "Example"

        ```java
        --8<-- "modules/01-core-java/src/examples/java/lab/corejava/questions/Q59ListCopies.java"
        ```

### Why can TreeSet and HashSet disagree on BigDecimal duplicates, and when is TreeMap useful? { #q60 }

??? question "Reveal answer"

    **Short Answer:** HashSet uses equals and hashCode; TreeSet uses comparison equality. BigDecimal.equals includes scale, while compareTo ignores it. TreeMap adds sorted lookup and range navigation when ordering is part of the requirement.

    **Internal Mechanism:** TreeSet is backed by a TreeMap; red-black tree balancing supports logarithmic basic operations. floor and ceiling find neighbors without scanning all keys. Comparators need a consistent contract and suitable tie-breakers; a tie collapses distinct values in sorted sets.

    **Common Mistake:** Assuming a successful hash-set test proves sorted-set semantics. Decide whether scale is meaningful and normalize intentionally rather than accidentally changing identity when switching collections.

    [Concept](/topics/core-java/concepts.md#treeset-comparable-vs-comparator)

    ??? example "Example"

        ```java
        --8<-- "modules/01-core-java/src/examples/java/lab/corejava/questions/Q60SortedIdentity.java"
        ```

### How do fail-fast, snapshot, and weakly consistent iterators differ? { #q61 }

??? question "Reveal answer"

    **Short Answer:** Fail-fast iterators detect some structural changes on a best-effort basis. CopyOnWriteArrayList iterators use a fixed array snapshot. ConcurrentHashMap iterators are weakly consistent and may reflect some updates without providing a global snapshot.

    **Internal Mechanism:** ArrayList-style iterators compare modification counts. Copy-on-write mutations allocate a replacement array, leaving existing iterators on the old one. Weak traversal tolerates updates but is not a point-in-time transaction. Iterator.remove, where supported, is different from modifying the source through an unrelated call.

    **Common Mistake:** Using ConcurrentModificationException as a synchronization protocol, calling snapshot iteration weakly consistent as if identical, or overlooking the copy cost and retained old arrays in write-heavy copy-on-write workloads.

    [Concept](/topics/core-java/concepts.md#fail-fast-and-weakly-consistent-iterators)

    ??? example "Example"

        ```java
        --8<-- "modules/01-core-java/src/examples/java/lab/corejava/questions/Q61IteratorContracts.java"
        ```

### Which guarantees do ConcurrentHashMap compute, merge, and putIfAbsent actually provide? { #q62 }

??? question "Reveal answer"

    **Short Answer:** Their documented updates are atomic for a mapping, not for an entire multi-key business transaction or for later mutations of the stored value. A get followed by put is still two operations.

    **Internal Mechanism:** Modern implementations combine volatile publication, CAS, and bin-level coordination rather than locking the whole map for every operation. Remapping functions should be short and must respect recursive-update restrictions. Returning null from compute removes a mapping; null keys and values are prohibited.

    **Common Mistake:** Doing blocking I/O or irreversible side effects inside remapping callbacks. LongAdder can reduce contention for statistics, but sum is not an atomic snapshot during concurrent updates.

    [Concept](/topics/core-java/concepts.md#atomic-operations-compute-merge-putifabsent)

    ??? example "Example"

        ```java
        --8<-- "modules/01-core-java/src/examples/java/lab/corejava/questions/Q62AtomicMapUpdates.java"
        ```

### What does happens-before guarantee that wall-clock ordering does not? { #q64 }

??? question "Reveal answer"

    **Short Answer:** Happens-before defines visibility and ordering between actions under the JMM; elapsed time alone does not establish it. Publish initialized state through volatile, locks, concurrent structures, or another documented synchronization boundary.

    **Internal Mechanism:** Writes before a volatile publication are visible to a reader that observes it. Unlock/lock on the same monitor, thread start, and successful join supply other edges. A local reference is thread-confined, but the heap object it points to may be shared. Fences enforce ordering constraints; thinking only in terms of CPU cache flushing is incomplete.

    **Common Mistake:** Publishing a ready flag before filling the data, allowing this to escape a constructor, or treating volatile count++ as atomic. The single-threaded example illustrates the publication API, not an empirical proof of the JMM.

    [Concept](/topics/core-java/concepts.md#what-is-happens-before)

    ??? example "Example"

        ```java
        --8<-- "modules/01-core-java/src/examples/java/lab/corejava/questions/Q64SafePublication.java"
        ```

### Where should exceptions be translated and logged without leaking internal details? { #q66 }

??? question "Reveal answer"

    **Short Answer:** Translate where an abstraction can add meaning, preserve the original cause, and log once at the responsible boundary. Distinguish expected absence, invalid input, and operational failure rather than converting all of them to null.

    **Internal Mechanism:** Throwable chaining retains the originating stack and cause. An API boundary can return a stable public error and correlation ID while restricted logs retain diagnostic context. Sanitize untrusted log fields and exclude secrets; hiding a response stack trace is not a substitute for secure logs.

    **Common Mistake:** Catching Exception around a whole workflow, swallowing failures, logging and rethrowing at every layer, or serializing the internal exception message to a client. Use ordinary results for frequent expected outcomes rather than allocating exceptions for normal branching.

    [Concept](/topics/core-java/concepts.md#handle-exceptions-at-the-appropriate-layer)

    [Related review](/topics/core-java/code-review.md#optional-and-exception-misuse) · [Correct design](/topics/core-java/solutions.md#explicit-absence-and-failure)

    ??? example "Example"

        ```java
        --8<-- "modules/01-core-java/src/examples/java/lab/corejava/questions/Q66ExceptionBoundary.java"
        ```

### How do takeWhile and dropWhile differ from filter, and can a stream be reused? { #q68 }

??? question "Reveal answer"

    **Short Answer:** On ordered input, takeWhile selects the longest matching prefix, dropWhile removes it, and filter evaluates the predicate across the traversal. A stream is single-use; create another from the source rather than caching a consumed stream.

    **Internal Mechanism:** Sources include collections, arrays, bounded iterate, generate with a suitable limit, and ofNullable. Short-circuit terminals may stop traversal early, but an upstream sorted stage can require the full finite input; sorted on an infinite source can prevent completion. Stateful stages change buffering and termination behavior.

    **Common Mistake:** Treating takeWhile as a shorter spelling of filter, sorting an unbounded source before limit, or putting required business effects in peek when traversal stages may be elided.

    [Concept](/topics/core-java/concepts.md#short-circuiting)

    [Related review](/topics/core-java/code-review.md#stream-and-parallel-side-effects) · [Correct design](/topics/core-java/solutions.md#deterministic-order-reporting)

    ??? example "Example"

        ```java
        --8<-- "modules/01-core-java/src/examples/java/lab/corejava/questions/Q68StreamSourcesAndPrefixes.java"
        ```

### When should aggregation use reduce versus collect, and what must a parallel combiner satisfy? { #q69 }

??? question "Reveal answer"

    **Short Answer:** Use reduce for value reduction with a valid identity and associative operation; use collect for mutable result accumulation with independently supplied containers. Never share one mutable reduce identity across parallel partitions.

    **Internal Mechanism:** Parallel reduction combines partial results, so subtraction or a wrong identity can change results with partitioning. Collectors compose grouping, partitioning, mapping/filtering/flatMapping downstream, statistics, joining, and teeing. toMap requires an explicit duplicate policy when keys can repeat; collectingAndThen adds a finishing transformation.

    **Common Mistake:** Assuming a merge function may arbitrarily keep either business record, using sorted().findFirst instead of a single-pass min, or assuming concurrent collectors preserve encounter order. Bound group cardinality and buffered result sizes.

    [Concept](/topics/core-java/concepts.md#reduce-vs-collect)

    [Related review](/topics/core-java/code-review.md#stream-and-parallel-side-effects) · [Correct design](/topics/core-java/solutions.md#deterministic-order-reporting)

    ??? example "Example"

        ```java
        --8<-- "modules/01-core-java/src/examples/java/lab/corejava/questions/Q69ReductionAndCollectors.java"
        ```

### What does encounter order mean for findFirst, forEachOrdered, and numeric stream processing? { #q70 }

??? question "Reveal answer"

    **Short Answer:** Encounter order comes from the source or an ordering operation, not numeric value. findFirst respects it; findAny may select any element. forEachOrdered orders terminal actions even for a parallel stream, while upstream work can still run concurrently.

    **Internal Mechanism:** unordered relaxes an ordering constraint rather than shuffling data. Primitive streams provide sum, average, ranges, and statistics without requiring boxed elements throughout. range excludes its end and rangeClosed includes it. mapMulti can emit several results through a consumer without creating a nested stream for each input.

    **Common Mistake:** Expecting findFirst to return the minimum, relying on parallel forEach order, or assuming mapMulti guarantees zero allocation. Preserve ordering only where the contract needs it and measure performance rather than claiming automatic speedups.

    [Concept](/topics/core-java/concepts.md#encounter-order)

    [Related review](/topics/core-java/code-review.md#stream-and-parallel-side-effects) · [Correct design](/topics/core-java/solutions.md#deterministic-order-reporting)

    ??? example "Example"

        ```java
        --8<-- "modules/01-core-java/src/examples/java/lab/corejava/questions/Q70OrderAndPrimitiveStreams.java"
        ```

### How can a stream report per-item failures without silently losing input records? { #q71 }

??? question "Reveal answer"

    **Short Answer:** Choose explicitly between fail-fast, typed per-item results, and deliberate skipping with accounting. A result per input preserves partial-failure information instead of silently dropping bad items.

    **Internal Mechanism:** JDK Function does not declare checked exceptions; a small adapter can wrap an IOException as UncheckedIOException while preserving its cause, or map to a domain result. Catching around the terminal aborts the remaining traversal; it does not resume at the next element or roll back prior effects.

    **Common Mistake:** Sneaky-throw adapters that conceal the API's failure contract, broad catches hiding defects, and logging then returning an empty stream without reject counts. Bound retained error reports and prefer a loop when recovery needs complex control flow.

    [Concept](/topics/core-java/concepts.md#failing-one-element-without-failing-the-pipeline)

    [Related review](/topics/core-java/code-review.md#stream-and-parallel-side-effects) · [Correct design](/topics/core-java/solutions.md#deterministic-order-reporting)

    ??? example "Example"

        ```java
        --8<-- "modules/01-core-java/src/examples/java/lab/corejava/questions/Q71PerItemFailures.java"
        ```

### How do Optional map, flatMap, and stream differ when composing lookups? { #q72 }

??? question "Reveal answer"

    **Short Answer:** map transforms a present value, flatMap composes an Optional-returning function without nesting, and stream converts presence to zero or one stream element.

    **Internal Mechanism:** map converts a null mapping result to empty, while flatMap requires the mapper to return a non-null Optional. Absence short-circuits mapping. The example uses an internal value solely to illustrate composition, not as a recommendation for Optional fields in DTOs or persistence entities.

    **Common Mistake:** Returning null instead of Optional.empty, using get without an absence policy, or confusing an empty result with a failed dependency. Keep Optional primarily at return boundaries and avoid treating value-based instances as identity or lock tokens.

    [Concept](/topics/core-java/concepts.md#optional)

    [Related review](/topics/core-java/code-review.md#optional-and-exception-misuse) · [Correct design](/topics/core-java/solutions.md#explicit-absence-and-failure)

    ??? example "Example"

        ```java
        --8<-- "modules/01-core-java/src/examples/java/lab/corejava/questions/Q72OptionalComposition.java"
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

### A worker catches InterruptedException, logs it, and continues. How would you preserve cancellation?

??? question "Reveal answer"

    **Short Answer:** Propagate InterruptedException when the API permits it. Otherwise restore the interrupt flag and stop the current operation; merely logging and continuing discards cancellation.

    **Deep Explanation:** Interruption is a cooperative signal, not a forced thread kill. The caller may be shutting down an executor or cancelling a workflow. Continuing after the signal can keep resources busy beyond the caller's deadline.

    **Internal Mechanism:** Interruptible blocking APIs such as CountDownLatch.await throw InterruptedException and clear the status. A catch boundary that cannot propagate should call Thread.currentThread().interrupt() before returning or translating the failure.

    **Common Mistake:** Restoring the flag but immediately retrying the same blocking operation in a loop, creating repeated failures or a busy loop. Also distinguish interruption from a business failure that is safe to retry.

    **Production Consideration:** Test cancellation while idle and during work. Use bounded I/O timeouts because interruption alone does not cancel every driver or external operation. Shutdown must define who releases owned resources.

    **Follow-up Questions:** What if the API allows throws InterruptedException? Which operations in your worker actually respond to interruption? How will you bound shutdown when a remote call does not?

    [Concept](/topics/core-java/concepts.md#handle-interruptedexception-correctly)

    ??? example "Example"

        ```java
        --8<-- "modules/01-core-java/src/examples/java/lab/corejava/questions/Q41InterruptCancellation.java"
        ```

### Registration changes whenever email delivery or storage changes. How would SRP and DIP guide the refactor? { #q43 }

??? question "Reveal answer"

    **Short Answer:** Separate business policy from storage and notification adapters. Let the use case depend on narrow abstractions supplied through its constructor; SRP identifies reasons to change, while DIP sets dependency direction.

    **Deep Explanation:** A class is not single-responsibility merely because it has one public method. Registration rules, SQL mapping, and email transport change for different reasons. Keep orchestration explicit rather than replacing one large class with an opaque chain of callbacks.

    **Internal Mechanism:** Constructor-injected interfaces or functional interfaces let the same policy run with different adapters. The example injects a repository operation and verifies its observable effect without a framework.

    **Common Mistake:** Calling dependency injection the same thing as DIP: injecting a concrete vendor client still couples policy to that vendor. Conversely, an interface for every trivial helper adds ceremony without isolating a real change axis.

    **Production Consideration:** A save followed by a notification is not atomic merely because responsibilities are separated. Define transaction boundaries and use durable delivery when notification must survive failure. Keep validation and persistence contracts testable.

    **Follow-up Questions:** Which team or requirement drives each change? Who owns the abstraction? What happens if saving succeeds but notification fails?

    [Concept](/topics/core-java/concepts.md#srp-single-responsibility-principle)

    ??? example "Example"

        ```java
        --8<-- "modules/01-core-java/src/examples/java/lab/corejava/questions/Q43ResponsibilityAndDependency.java"
        ```

### A new discount type requires editing every checkout branch. How would you apply OCP without overengineering? { #q44 }

??? question "Reveal answer"

    **Short Answer:** Move genuinely variable pricing behavior behind a strategy while keeping stable checkout orchestration unchanged. OCP protects a chosen extension axis; it does not prohibit all edits.

    **Deep Explanation:** An open-ended provider ecosystem benefits from injected strategies. A small closed domain may be clearer as an enum or an exhaustive sealed switch; replacing every switch with polymorphism is not automatically an improvement.

    **Internal Mechanism:** The caller supplies the discount operation; checkout invokes the contract without knowing the concrete rule. Validate that every implementation preserves currency, nonnegative totals, and rounding rules.

    **Common Mistake:** Growing an unbounded registry of strategies without defining selection, priority, or error behavior. Adding an extension point before there is a credible variation also creates needless indirection.

    **Production Consideration:** Treat new policies as behavior changes: version or audit the selected rule, test common contract cases, and measure the cost of remote dependencies. The integer example uses minor units only to isolate the extension mechanism.

    **Follow-up Questions:** When is a sealed switch preferable? How do you reject two rules claiming the same input? Which invariants must every strategy satisfy?

    [Concept](/topics/core-java/concepts.md#ocp-openclosed-principle)

    ??? example "Example"

        ```java
        --8<-- "modules/01-core-java/src/examples/java/lab/corejava/questions/Q44OpenClosedPolicy.java"
        ```

### A read-only archive throws from save on a shared repository interface. What do LSP and ISP suggest? { #q45 }

??? question "Reveal answer"

    **Short Answer:** Split read and write capabilities so readers need only a read contract. Do not promise a save operation for an implementation that cannot honor it.

    **Deep Explanation:** LSP concerns behavioral substitutability: preconditions, postconditions, and invariants, not just matching method signatures. ISP narrows each client dependency so unsupported capabilities need not be advertised.

    **Internal Mechanism:** Java type-checks the method surface; it cannot prove the promised business behavior. The example makes the export client accept only Readable, allowing a read-only archive without fake writes.

    **Common Mistake:** Returning success without saving, silently dropping writes, or adding unexpected UnsupportedOperationException where the base contract promises persistence. Optional operations are legitimate only when the interface documents them.

    **Production Consideration:** Publish contract tests for adapters and define failure/consistency semantics. Capability splitting adds types, but it keeps authorization and read-only deployment boundaries visible. Do not fragment one coherent operation into dozens of tiny interfaces.

    **Follow-up Questions:** Can a subtype strengthen input requirements? When is UnsupportedOperationException an allowed contract? How would you test third-party implementations?

    [Concept](/topics/core-java/concepts.md#lsp-liskov-substitution-principle)

    ??? example "Example"

        ```java
        --8<-- "modules/01-core-java/src/examples/java/lab/corejava/questions/Q45CapabilityContracts.java"
        ```

### A record containing byte[] is shared between requests. How would you protect its invariants? { #q47 }

??? question "Reveal answer"

    **Short Answer:** Validate in the compact constructor, copy mutable inputs, and prevent accessors from exposing mutable storage. Final components alone provide only shallow immutability.

    **Deep Explanation:** A copy in the constructor removes the input alias; returning that same array from the accessor would reintroduce an output alias. Nested collections need immutable elements or deeper copying according to the domain.

    **Internal Mechanism:** Compact-constructor parameters are implicitly assigned to fields after the body. Reassigning the bytes parameter to a clone changes the stored reference. The overridden accessor returns another clone.

    **Common Mistake:** Assuming List.copyOf deep-copies elements, or assuming defensive array copying supplies content-based record equality. Generated equality for an array component still uses array identity; design content equality separately when required.

    **Production Consideration:** Copying costs memory and CPU proportional to payload size. Bound input sizes and consider an immutable representation for hot paths. Do not let this escape during construction; use a safe publication boundary for sharing.

    **Follow-up Questions:** How would you implement array-content equality? What if the record contains a List of mutable objects? When is one immutable shared representation cheaper than copying per request?

    [Concept](/topics/core-java/concepts.md#records)

    [Related review](/topics/core-java/code-review.md#mutable-map-key) · [Correct design](/topics/core-java/solutions.md#immutable-map-identity)

    ??? example "Example"

        ```java
        --8<-- "modules/01-core-java/src/examples/java/lab/corejava/questions/Q47DefensiveRecord.java"
        ```

### A shared StringBuffer occasionally loses a message during read-and-clear. Why are synchronized methods insufficient? { #q52 }

??? question "Reveal answer"

    **Short Answer:** Each synchronized operation is safe individually; toString followed by setLength is a compound workflow. Protect the whole operation with one monitor or use a queue with an atomic removal API.

    **Deep Explanation:** Another writer can append between the snapshot and clear. The clear then deletes a message that was not included in the snapshot, even though every individual method behaved correctly.

    **Internal Mechanism:** The example synchronizes on the same buffer monitor used by its synchronized methods. Monitor acquisition is reentrant. Every operation participating in a larger invariant must follow a compatible locking protocol.

    **Common Mistake:** Changing StringBuilder to StringBuffer and declaring the whole workflow thread-safe, or locking an unrelated object while other clients keep using only the buffer monitor.

    **Production Consideration:** Prefer thread-confined builders for formatting and a bounded message queue for producer-consumer delivery. Coarse locking serializes callers and still does not provide durability or cross-process coordination.

    **Follow-up Questions:** What if a writer appends in two separate calls? Would a concurrent queue satisfy the business operation? How do you prevent unbounded buffering?

    [Concept](/topics/core-java/concepts.md#stringbuffer-mutable-thread-safe)

    ??? example "Example"

        ```java
        --8<-- "modules/01-core-java/src/examples/java/lab/corejava/questions/Q52BufferAtomicity.java"
        ```

### Two AtomicInteger balances still permit an inconsistent transfer. How would you enforce the invariant? { #q65 }

??? question "Reveal answer"

    **Short Answer:** Protect the whole transfer and every consistent read with one shared lock, or atomically replace one immutable combined state. Two individually atomic updates do not form an atomic transfer.

    **Deep Explanation:** A reader can run between debit and credit and observe a total that never existed as a complete transaction. Locking each account independently without a consistent acquisition order can introduce deadlock.

    **Internal Mechanism:** The example synchronizes transfer and snapshot on the same instance monitor. Alternatively AtomicReference replaces one immutable pair through CAS; retry functions must be side-effect-free because they can run more than once.

    **Common Mistake:** Reading a synchronized writer's fields without the same synchronization, or assuming static synchronized and instance synchronized acquire the same monitor. The former locks the Class object; the latter locks one instance.

    **Production Consideration:** Locks serialize contending operations; CAS may retry under contention. Neither coordinates service replicas or survives process failure. Real durable account transfers require an authoritative transaction and recovery design, not only JVM-local synchronization.

    **Follow-up Questions:** How would consistent reads acquire the lock? When would a versioned immutable snapshot help? What changes if accounts live in different services?

    [Concept](/topics/core-java/concepts.md#advanced-example-correct-bank-transfer)

    ??? example "Example"

        ```java
        --8<-- "modules/01-core-java/src/examples/java/lab/corejava/questions/Q65MultiFieldInvariants.java"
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

### A daily 02:30 job skips a run in March and runs twice in October. What would you investigate?

??? question "Reveal answer"

    **Short Answer:** Check the configured region zone and daylight-saving transitions. A local wall time may have zero valid offsets in a gap or two during an overlap; define an explicit skip, shift, or single-run policy.

    **Deep Explanation:** A daily local schedule and a fixed 24-hour interval express different requirements. During a spring transition, adding one calendar day can advance the timeline by 23 hours, while adding 24 elapsed hours can change the displayed local hour.

    **Internal Mechanism:** ZoneRules.getValidOffsets distinguishes gaps, ordinary times, and overlaps. LocalDateTime alone cannot select an instant. ZonedDateTime resolves using zone rules, so inspect its default resolution rather than assuming it matches business policy.

    **Common Mistake:** Replacing all schedules with UTC without checking whether users expect a fixed local time. Another is using the host default zone, making behavior change across deployments.

    **Production Consideration:** Record the intended local date, region zone, selected offset, and execution instant. Use a durable idempotency key for each intended occurrence, inject Clock for tests, and test both transitions with the deployed timezone data.

    **Follow-up Questions:** Should a missing time be skipped or shifted? Which offset wins in an overlap? How do restarts and scheduler misfires interact with deduplication?

    [Concept](/topics/core-java/concepts.md#javatime-jsr-310)

    ??? example "Example"

        ```java
        --8<-- "modules/01-core-java/src/examples/java/lab/corejava/questions/Q42DstScheduling.java"
        ```

### Queue depth and heap grow continuously while the database slows. What should you change first? { #q63 }

??? question "Reveal answer"

    **Short Answer:** Measure arrival and service rates, then bound admission and define overload behavior. A thread-safe unbounded queue protects structure, not memory or downstream capacity.

    **Deep Explanation:** If producers remain faster than consumers, the backlog grows until memory or latency budgets fail. Changing the queue implementation cannot fix a persistent rate imbalance. Decide whether callers should wait briefly, be rejected, or use a durable external backlog.

    **Internal Mechanism:** ArrayBlockingQueue has fixed capacity; offer can reject without waiting, while put waits interruptibly. LinkedBlockingQueue needs an explicit capacity when a bound matters. ConcurrentLinkedQueue is non-blocking but unbounded; ArrayDeque is useful for thread-confined queue work.

    **Common Mistake:** Assuming synchronizedMap iteration needs no extra locking, or selecting ConcurrentSkipListMap when no sorted access is needed. Choose collections from access pattern and capacity requirements, not simply the word concurrent.

    **Production Consideration:** Track oldest-item age, rejection count, offered rate, and database concurrency. Bound retries and preserve idempotency so overload is not amplified. Choose a rejection response and deadline policy before deploying the bound.

    **Follow-up Questions:** What is the maximum acceptable queueing time? Does the backlog need to survive restart? How do all replicas share the downstream capacity budget?

    [Concept](/topics/core-java/concepts.md#thread-safe-collections-and-concurrenthashmap-internals)

    ??? example "Example"

        ```java
        --8<-- "modules/01-core-java/src/examples/java/lab/corejava/questions/Q63QueueAdmission.java"
        ```

### The first request fails during initialization; later requests say Could not initialize class. How do you diagnose it? { #q67 }

??? question "Reveal answer"

    **Short Answer:** Find the earliest initialization failure and its cause chain. Later NoClassDefFoundError can mean an erroneous class initialization state, not just a missing jar.

    **Deep Explanation:** Inspect startup logs and the first failing request before changing dependencies. A static initializer may fail because of invalid configuration, missing native libraries, or a dependency exception. Correct the cause and replace the affected process or loader; repeated calls do not normally retry initialization.

    **Internal Mechanism:** The JVM initializes a class once per defining loader. An initializer exception can surface as ExceptionInInitializerError; subsequent active uses of that erroneous class fail. ClassNotFoundException instead commonly comes from explicit loading when the requested definition cannot be found.

    **Common Mistake:** Adding catch(Throwable) and retrying forever. OutOfMemoryError and StackOverflowError are different failures requiring memory/recursion diagnosis, and an exhausted process may not be able to allocate a normal error response.

    **Production Consideration:** Preserve the first cause, alert on startup failures, and fail readiness rather than serving repeated errors. The example triggers only a controlled initialization failure; never induce real OOM or stack exhaustion as an ordinary test.

    **Follow-up Questions:** How does a missing transitive dependency differ? What if an initializer already threw an Error? Which runtime evidence distinguishes heap exhaustion, native memory pressure, and unbounded recursion?

    [Concept](/topics/core-java/concepts.md#noclassdeffounderror)

    ??? example "Example"

        ```java
        --8<-- "modules/01-core-java/src/examples/java/lab/corejava/questions/Q67InitializationFailure.java"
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


## Practice Q&A

Quick-recall questions. Answers are collapsed; think before revealing. The canonical
versions of these questions, with runnable example classes, live in the sections above.

### What does `map.get("a")` print after putting the same key twice?

```java
Map<String, Integer> map = new HashMap<>();
map.put("a", 1);
map.put("a", 2);
System.out.println(map.get("a"));
```

Canonical: [How HashMap finds a key](#how-does-hashmap-find-a-key)

??? question "Reveal answer"
    - **Prints `2` — the second `put` overwrites.**
    - `put` replaces the value when `equals`/`hashCode` match an existing key.
    - `put` returns the **previous** value (`1`); `putIfAbsent` would keep `1`.
    - **Rare case:** a key whose fields change after insertion can change its hash — later `get` returns `null` even though the entry exists.
    - **Fix:** use `putIfAbsent`/`merge`/`compute` when overwrite is not intended; keep keys immutable.
    - **Takeaway:** `put` is upsert, not insert-only.

### What happens when `10 / 0` is caught as `Exception`?

```java
try {
    int x = 10 / 0;
} catch (Exception e) {
    System.out.println("Error");
}
```

Canonical: [Checked versus unchecked exceptions](#checked-versus-unchecked-exceptions)

??? question "Reveal answer"
    - **Prints `Error` — integer division by zero throws `ArithmeticException`.**
    - `ArithmeticException` is a `RuntimeException`, caught by `catch (Exception e)`.
    - **Rare case 1:** `10.0 / 0` does **not** throw — floating-point division yields `Infinity`.
    - **Rare case 2:** `Integer.MIN_VALUE / -1` does not throw either — it overflows silently to `MIN_VALUE`.
    - **Fix:** guard zero divisors explicitly; catch `ArithmeticException` (or `RuntimeException`) when that is the real signal.
    - **Takeaway:** division-by-zero behavior depends on the operand types.

### What is the contract between `equals()` and `hashCode()`, and what breaks if you override only one?

Canonical: [Equality contract](#what-contract-connects-equals-and-hashcode)

??? question "Reveal answer"
    - **Equal objects must have equal hash codes; overriding only one method breaks hash-based collections.**
    - **Contract:** `a.equals(b)` ⇒ `a.hashCode() == b.hashCode()`; equal hashes do **not** imply equality; both must be consistent and stable while used as keys.
    - **Only `equals`:** equal objects land in different buckets → `HashMap.get`/`HashSet.contains` miss entries that exist.
    - **Only `hashCode`:** equal objects collide in the same bucket but are treated as distinct → duplicate keys/elements.
    - **Failure:** mutable fields used in both methods move an existing key to the "wrong" bucket — the object is stored but unfindable.
    - **Fix:** implement both from the same immutable fields (IDE/`Objects.hash`), or use records; never mutate key state after insertion.
    - **Takeaway:** `hashCode` picks the bucket, `equals` decides identity inside it — they are one contract.

### What is the difference between an immutable and an unmodifiable object?

??? question "Reveal answer"
    - **Immutable objects cannot change; unmodifiable objects only block mutation through that reference.**
    - **Immutable:** state fixed at construction — no mutators, defensive copies of mutable components, `final` class (e.g. `String`, records with immutable components, `List.of`).
    - **Unmodifiable:** a *view* such as `Collections.unmodifiableList(list)` — `add` throws `UnsupportedOperationException`, but the **backing list can still change** and the view reflects it.
    - **Failure:** caching an unmodifiable view while the owner keeps mutating the source → readers see surprising changes; it is not thread-safe either.
    - **Fix:** for a true snapshot use `List.copyOf` (copies, rejects nulls); reserve views for "read-only API over owned state".
    - **Takeaway:** unmodifiable restricts the caller; immutable restricts everyone.

### How can inheritance break the symmetry of `equals()`?

??? question "Reveal answer"
    - **A subclass that compares on extra fields makes `a.equals(b) != b.equals(a)`.**
    - **Mechanism:** `Point.equals` checks `instanceof Point` + x/y; `ColorPoint.equals` additionally checks color. `p.equals(cp)` is `true` (color ignored) but `cp.equals(p)` is `false` — symmetry violated.
    - **Also broken:** `instanceof`-based equals lets a subclass pass the parent's test; `getClass()`-based equals preserves symmetry but rejects subclasses (Liskov tension).
    - **Consequence:** collections behave erratically — `contains`/`remove` depend on which side's `equals` runs.
    - **Fix:** prefer composition (a `ColorPoint` *has* a `Point`), make classes `final`, or compare only against a well-defined abstraction (the `java.util` collection interfaces do this deliberately).
    - **Takeaway:** there is no way to extend an instantiable class and add a value component while keeping `equals` symmetric — that is a known theorem, not a style preference.


## Related

- [Concepts](/topics/core-java/concepts.md)
- [Code review](/topics/core-java/code-review.md)

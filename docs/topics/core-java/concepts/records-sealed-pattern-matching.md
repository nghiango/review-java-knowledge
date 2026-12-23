## Records, sealed classes, and pattern matching

Java 16–21 turned "model a small closed domain" from a JavaBeans exercise into first-class
language features. Together, records + sealed + pattern matching replace both `instanceof`/`get`
chains and visitor-pattern boilerplate.

### Records

A `record` is a transparent carrier for immutable data. Declaring components generates the
canonical constructor, accessors (`name()`, not `getName()`), `equals`/`hashCode`/`toString`, and
the field storage:

- **Compact constructor** — validation without re-assigning components:
  `record Range(int lo, int hi) { Range { if (lo > hi) throw new IllegalArgumentException(); } }`.
  Parameters are assigned implicitly *after* the body runs.
- **Shallow immutability only** — components are `final`, but a `List` component is still mutable
  state. Records holding mutable references need defensive copies in the compact constructor.
- **Not a bean** — no no-arg constructor, no setters, fields live in a `RecordComponent`; Jackson
  handles them natively, JPA entities cannot be records.
- **Static members allowed, instance fields forbidden** — a record cannot declare extra state.

### Enums

An `enum` is a fixed set of singleton instances: final class, private constructor, each constant a
`public static final` field. Instances can carry state and behavior (constant-specific method
bodies). `EnumSet`/`EnumMap` give bit-vector performance; `values()`/`valueOf` are compiler-generated.
Because `enum` extends `java.lang.Enum` implicitly, it cannot extend a class — but can implement
interfaces (the standard way to inject it into a sealed hierarchy).

### Sealed types

`sealed` + `permits` closes a hierarchy: only named subclasses may extend it, and each must be
`final`, `sealed` (continuing the closure), or `non-sealed` (re-opening). Permitted subtypes must
live in the same package/module — enabling the compiler to know *all* variants, which is what makes
exhaustive `switch` possible.

### Choosing: enum vs sealed vs open interface

The deciding question is **what is fixed**: the *instances*, the *types*, or nothing.

| | Enum | Sealed hierarchy | Open interface |
|---|---|---|---|
| What is closed | Fixed set of named **instances** | Fixed set of **types**, unlimited instances each | Nothing — anyone may implement |
| Variant shape | Same shape; constant-specific behavior via method bodies | Each variant carries different state (records fit naturally) | Each implementor free-form |
| Use when | `Status.NEW/PAID`, `DayOfWeek`, options in a protocol | `Result = Accepted | Rejected`, ASTs, commands, states with payloads | Plugins, SPIs, extension points |
| Iteration & containers | `values()`, `EnumSet` (bit vector), `EnumMap` | Iterate instances you create; no built-in registry | n/a |
| Exhaustive switch | Yes — missing constant is a compile error | Yes — missing subtype is a compile error | No — compiler cannot know all cases |

Heuristics, each runnable from `Q48ClosedDomains.java` ([full example](/topics/core-java/questions.md#q48)):

**One instance per variant, same data shape → enum.**

```java
--8<-- "modules/01-core-java/src/examples/java/lab/corejava/questions/Q48ClosedDomains.java:16:30"
```

Every instance is enumerable via `values()`, and `EnumSet`/`EnumMap` give bit-vector-fast
membership and per-constant storage.

**Unlimited instances per variant, different data per variant → sealed + records.**

```java
--8<-- "modules/01-core-java/src/examples/java/lab/corejava/questions/Q48ClosedDomains.java:32:51"
```

`Accepted` and `Rejected` carry different payloads, and the `switch` compiles only because the
compiler knows every permitted subtype — the "forgot a case" failure becomes a build break. The
deeper benefit: each variant carries *only* the fields it needs, so the type system makes invalid
combinations of fields unrepresentable (no `id` present-but-null on a `Rejected`).

**Callers or other teams must add variants → open interface.**

```java
--8<-- "modules/01-core-java/src/examples/java/lab/corejava/questions/Q48ClosedDomains.java:53:72"
```

`notifyAll` accepts any implementor — even a lambda the API never declared. Sealing `Notifier`
here would prevent exactly the extensibility it exists for; that is the design smell.

Mixed case is common in real domains: an enum for the closed set of statuses *plus* a sealed
hierarchy for the result payload — `Status` and `Result` above could sit in the same workflow.

There is also an orthogonal axis — **does the domain grow by new *variants* or new *operations*?**
With sealed + `switch`, adding an *operation* is easy (one new `switch`) but adding a *variant*
touches every `switch` site — deliberately so, via compile errors. With polymorphic dispatch
(operations as interface methods), adding a *variant* is easy (implement all operations in one
new class) but adding an *operation* touches every implementor. Sealed suits "variants stable,
operations grow"; interfaces suit "operations stable, variants grow". When both must grow freely,
that is the classic expression problem — and the honest answer is usually an open interface with
visitor-style extension.

### What happens when variants change

- **Recompiling everything** — the win: a `switch` missing the new enum constant or permitted
  subtype fails to compile, turning "forgot a case" into a build break instead of a missed
  `default`.
- **Separately compiled clients** — an old `switch` that meets the new variant at runtime throws
  `MatchException` (no `default` to fall through to). Adding a variant is a *breaking API change*:
  publish it as such, or keep an explicit `default` where graceful degradation is required.
- **Wire/API contracts** — compile-time safety stops at the JVM boundary. Polymorphic JSON
  (Jackson `@JsonTypeName`/`@JsonSubTypes`), Avro unions and protobuf `oneof` need stable,
  versioned type tags; renaming a subtype silently breaks deserialization of stored documents
  and in-flight messages. In event-driven systems, deploy *consumers* that understand the new
  variant *before* producers emit it — the compiler cannot check another service's `switch`.
- **Persistence** — never store `enum.ordinal()` as a durable identifier: reordering or inserting
  constants silently remaps stored data. Persist `name()` or an explicit code. Sealed subtypes need
  a discriminator column/type tag that is equally versioned.
- **Binary compatibility** — removing an enum constant or a permitted subtype breaks existing
  clients (`NoSuchFieldError` / linkage errors); adding is source-safe for callers but breaks
  exhaustiveness, as above.

### Pattern matching

| Form | Since | What it does |
|---|---|---|
| `instanceof` pattern | 16 | `if (o instanceof String s)` — tests *and* binds in one step; `s` is in scope where the compiler proves the test passed (flow scoping) |
| `switch` pattern | 21 | `case` labels take type patterns; dominance rules order patterns most-specific-first; `case null` handles null explicitly (no more implicit NPE) |
| Record patterns | 21 | `case CreditCard(var num, var limit)` — deconstructs components inline; nests arbitrarily (`case Box(String s)`) |
| Guarded patterns | 21 | `case CreditCard c when c.limit() > 10_000` — refines a pattern with a boolean expression |
| Exhaustiveness | 21 | `switch` over a sealed type must cover every subtype — adding a permitted class breaks compilation, turning "forgot a case" into a compile error instead of a missed `default` |

```java
--8<-- "modules/01-core-java/src/examples/java/lab/corejava/questions/Q24PatternMatchingSwitchExample.java:7:27"
```

**Senior trade-offs:** sealed + records + switch is the algebraic-data-type idiom — prefer it for
*closed* domains (commands, results, ASTs). For *open* extension points (plugins, SPIs), a normal
interface is correct — sealing a type users must implement is a design smell. Guarded patterns keep
business conditions inline but watch readability: more than ~2 `when` clauses usually means the
discrimination belongs inside the variant itself.

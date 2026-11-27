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

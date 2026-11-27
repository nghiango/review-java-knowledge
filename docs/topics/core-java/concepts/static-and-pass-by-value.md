## `static` and pass-by-value

### `static` — belonging to the class, not the instance

- **Static fields** live once per class (per `ClassLoader`) — shared across all instances and
  reachable without one. Also a GC-root category: a `static` collection that grows is a classic
  heap leak (see JVM: [memory leaks](../jvm/concepts.md#memory-leaks-in-a-garbage-collected-language)).
- **Static methods** have no `this`; they dispatch on the declared type, not the runtime object —
  they are *hidden*, not overridden. `@Override` on a static method is a compile error.
- **Static initialization order:** static fields and blocks run **once**, in textual order, at
  class initialization (first active use — see JVM class loading). Instance init runs per
  construction, *after* `super()`.
- **Static nested classes** hold no implicit reference to the enclosing instance; inner classes do
  — that hidden reference is a known memory-leak vector (JVM leak pattern #6).
- **`static` ≠ thread-safe:** a shared mutable static counter still races; `static` changes
  *ownership*, not *visibility* (JMM section covers what does).

```java
--8<-- "modules/01-core-java/src/examples/java/lab/corejava/examples/LanguageSemanticsDemo.java:43:55"
```

### Pass-by-value — the interview trap that never dies

Java is **always pass-by-value**. Objects are manipulated through references, so the *reference*
is what gets copied — not the object, and not the caller's variable. Consequences:

- The callee **can** mutate the shared object (visible to caller).
- The callee **cannot** reseat the caller's reference (`param = new X()` only redirects the local
  copy).
- "Passing an object is pass-by-reference" is wrong; there is no pass-by-reference in Java.

```java
--8<-- "modules/01-core-java/src/examples/java/lab/corejava/examples/LanguageSemanticsDemo.java:19:38"
```

Prints `aX`: `mutate` saw the same object, `reseat` could not touch the caller's variable. The same
rule explains why `swap(a, b)` cannot be written in Java — you can swap *fields inside* a shared
object, never two caller variables.
